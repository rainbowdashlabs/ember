/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceCategoryService;
import dev.chojo.ember.feature.finance.service.FinanceCollectedService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.finance.service.FinanceFundService;
import dev.chojo.ember.feature.finance.service.FinancePartnerService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.finance.service.FinanceShareService;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The giro account of the first demo station's support association, shared as manager with its federation
 * partner, the JF Partnerwache. The two full demo stations are not partners of each other; every full station is
 * a partner of the Partnerwache, which is the pairing the lending demo uses too.
 *
 * <p>The finances are not shared by pairing alone, so both sides switch the sharing of finances on first. The
 * Partnerwache then names Lisa Brandmeister to keep the books of the shared account and Jonas Löschzug to read it,
 * so its people find the account among their own. A first station whose giro account is shared already keeps the
 * share as it is, so seeding twice leaves one.
 *
 * <p>The giro account also has two funds: the association's own first fund and one held by the Partnerwache,
 * which is shared on its own with it. The Partnerwache collects its summer camp into that fund: the
 * plan and its dues stay with its members, the association keeps copies of them as its open items, and one member
 * has paid already through the share, booked on the youth fund and reported back. The plan is sent to the
 * association before that payment rather than left to the queued send, because the association can only book a
 * payment on a copy it holds.
 *
 * <p>The association's treasurer then reads a second bank statement for the giro account: the camp fee of another
 * member and the dues of one of its own members not billed with an invoice, so the demo's invoice for dues stays
 * open, both booked on import by the reference in their purpose, and the account's interest still waiting for
 * review.
 */
@Singleton
public class DemoFinancePartnerSeeder implements DemoSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoFinancePartnerSeeder.class);

    /** The address of the Partnerwache's member who keeps the books of the shared account. */
    static final String PARTNER_BOOKKEEPER = "team1@partner.ember";

    /** The address of the Partnerwache's member who reads the shared account. */
    static final String PARTNER_VIEWER = "team2@partner.ember";

    private static final String GIRO = "Girokonto";

    private static final String YOUTH_FUND = "Jugendfeuerwehr";

    /** The demo setting up the keeping station's side of the share, recorded in the change log. */
    private static final ChangeActor DEMO = ChangeActor.system("demo");

    private static final String CAMP = "Zeltlager";

    private static final long CAMP_FEE_CENTS = 12_000;

    /** The purpose of the interest line the demo statement leaves for review. */
    static final String INTEREST = "Zinsen";

    private static final long INTEREST_CENTS = 37;

    private final FinanceSetupService setup;
    private final FinanceShareService shares;
    private final FinancePartnerService partners;
    private final FederationService federation;
    private final StationRepository stations;
    private final AccountRepository accounts;
    private final StationMemberRepository members;
    private final FinanceFundService funds;
    private final FinanceCategoryService categories;
    private final FinanceDuesService dues;
    private final FinanceCollectedService collected;
    private final DemoSessions sessions;
    private final DemoClock clock;
    private final FinanceAccessService access;
    private final FinanceStatementService statements;
    private final FinanceClaimRepository claims;

    @Inject
    public DemoFinancePartnerSeeder(
            FinanceSetupService setup,
            FinanceShareService shares,
            FinancePartnerService partners,
            FederationService federation,
            StationRepository stations,
            AccountRepository accounts,
            StationMemberRepository members,
            FinanceFundService funds,
            FinanceCategoryService categories,
            FinanceDuesService dues,
            FinanceCollectedService collected,
            DemoSessions sessions,
            DemoClock clock,
            FinanceAccessService access,
            FinanceStatementService statements,
            FinanceClaimRepository claims) {
        this.setup = setup;
        this.shares = shares;
        this.partners = partners;
        this.federation = federation;
        this.stations = stations;
        this.accounts = accounts;
        this.members = members;
        this.funds = funds;
        this.categories = categories;
        this.dues = dues;
        this.collected = collected;
        this.sessions = sessions;
        this.clock = clock;
        this.access = access;
        this.statements = statements;
        this.claims = claims;
    }

    /** After the finances of the stations and the federation with the Partnerwache are both in place. */
    @Override
    public int order() {
        return FEDERATED_MODULES;
    }

    @Override
    public void seed(DemoRunContext run) {
        var station = run.primaryStation();
        if (!share(station.stationId(), run.federation().partnerStationId())) return;
        var treasurer = station.members().betreuer().get(DemoFinanceSeeder.TREASURER_PLACE);
        settleByStatement(station.station(), sessions.of(station.station(), treasurer.id()));
    }

    /**
     * Shares a station's giro account with its partner as manager and names the partner's people for it, unless
     * it is shared already.
     *
     * @param stationId        the station keeping the giro account
     * @param partnerStationId the partner it is shared with
     * @return whether this call shared it, false where it was shared before or the station has no giro account
     */
    boolean share(int stationId, int partnerStationId) {
        var giro = giroOf(stationId);
        if (giro.isEmpty() || !shares.sharesOf(giro.get()).isEmpty()) return false;
        var ours = partnerRow(stationId, partnerStationId);
        var theirs = partnerRow(partnerStationId, stationId);
        for (var row : List.of(ours, theirs)) {
            federation.setCapability(row.id(), CapabilityType.FINANCE_SHARE, Direction.IMPORT, true);
            federation.setCapability(row.id(), CapabilityType.FINANCE_SHARE, Direction.EXPORT, true);
        }
        shares.share(giro.get(), ours.id(), FinanceShareLevel.MANAGER, DEMO);
        var shared = partners.sharedAccounts(partnerStationId).stream()
                .filter(account -> GIRO.equals(account.name()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The Partnerwache does not see the shared giro account"));
        partners.setRoles(
                partnerStationId,
                shared.id(),
                person(partnerStationId, PARTNER_BOOKKEEPER),
                person(partnerStationId, PARTNER_VIEWER));
        log.info("Demo: Shared the giro account of station {} with station {}", stationId, partnerStationId);
        collectCamp(stationId, partnerStationId, giro.get(), ours);
        return true;
    }

    /**
     * Reads a bank statement for the giro account that settles a partner's copied camp fee and the dues of an own
     * member by the reference in their purpose, and leaves the account's interest for review.
     */
    private void settleByStatement(Station station, StationSession keeper) {
        var giro = giroOf(station.id()).orElseThrow();
        var open = claims.openOn(giro.id());
        var copy =
                open.stream().filter(claim -> claim.originPartnerId() != null).findFirst();
        var own = open.stream()
                .filter(claim -> claim.duesEntryId() != null)
                .filter(claim -> !claims.billed(claim.id()))
                .findFirst();
        var day = clock.of(station).today();
        var csv = new StringBuilder(DemoFinanceSeeder.STATEMENT_HEADER);
        copy.ifPresent(claim -> csv.append(line(day, claim.openCents(), claim.purpose(), "Familie Weber")));
        own.ifPresent(claim -> csv.append(line(day, claim.openCents(), claim.purpose(), claim.partyName())));
        csv.append(line(day, INTEREST_CENTS, INTEREST, "Sparkasse Musterstadt"));
        statements.upload(
                access.actorOf(keeper),
                new ReadableAccount(giro, AccountAccess.BOOKKEEPER),
                FinanceStatementService.requestFile(DemoUpload.of(
                        "umsaetze-zeltlager.csv", "text/csv", csv.toString().getBytes(StandardCharsets.UTF_8))),
                null,
                DemoFinanceSeeder.STATEMENT_COLUMNS,
                false);
        log.info("Demo: Read a statement settling a partner's camp fee and own dues on station {}", station.id());
    }

    private static String line(LocalDate day, long cents, String purpose, String name) {
        return DemoFinanceSeeder.statementRow(
                day, DemoFinanceSeeder.euros(cents), purpose.replace(';', ' '), name.replace(';', ' '), null);
    }

    /**
     * Shares the youth fire brigade's fund with the Partnerwache, and lets the Partnerwache
     * collect its summer camp into it, one member having paid already.
     */
    private void collectCamp(int stationId, int partnerStationId, FinanceAccount giro, FederationPartner ours) {
        var partnerName = stations.findById(partnerStationId)
                .orElseThrow(() -> new IllegalStateException("The demo seeded no station " + partnerStationId))
                .name();
        var youthHolder = setup.createHolder(
                stationId,
                new HolderDraft(partnerName, null, null, null, null, null, null, null, null, null, null),
                DEMO);
        var youth = funds.create(
                        giro,
                        new FundDraft(YOUTH_FUND, youthHolder.id(), 0L),
                        RestrictionAudience.empty(),
                        RestrictionAudience.empty(),
                        DEMO)
                .fund();
        shares.shareFund(stationId, youth, ours.id(), FinanceShareLevel.MANAGER, DEMO);
        var mirror = partners.sharedAccounts(partnerStationId).stream()
                .filter(account -> account.name().endsWith(" · " + YOUTH_FUND))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The Partnerwache does not see the shared youth fund"));
        partners.setRoles(
                partnerStationId,
                mirror.id(),
                person(partnerStationId, PARTNER_BOOKKEEPER),
                person(partnerStationId, PARTNER_VIEWER));
        int camp = categories.categories(stationId).stream()
                .filter(category -> CAMP.equals(category.name()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The demo seeded no camp category"))
                .id();
        var partnerStation = stations.findById(partnerStationId)
                .orElseThrow(() -> new IllegalStateException("The demo seeded no station " + partnerStationId));
        var keeper = sessions.of(partnerStation, memberId(partnerStationId, PARTNER_BOOKKEEPER));
        var today = clock.of(partnerStation).today();
        var plan = dues.create(
                keeper,
                new FinanceDuesService.DuesTarget(null, mirror.id()),
                new DuesPlanDraft(
                        camp,
                        CAMP + " " + today.getYear(),
                        today.getYear(),
                        CAMP_FEE_CENTS,
                        today.plusWeeks(4),
                        List.of(),
                        false,
                        null),
                RestrictionAudience.empty());
        collected.sync(partnerStationId, plan.id());
        dues.entries(keeper, plan).stream().findFirst().ifPresent(entry -> dues.pay(keeper, entry, today, null, null));
        log.info("Demo: Station {} collects its camp into the youth fund of station {}", partnerStationId, stationId);
    }

    private Optional<FinanceAccount> giroOf(int stationId) {
        return setup.accounts(stationId).stream()
                .map(found -> found.account())
                .filter(account -> GIRO.equals(account.name()))
                .findFirst();
    }

    /** The row with which one station federates with the other. */
    private FederationPartner partnerRow(int stationId, int otherStationId) {
        UUID otherUid = stations.findById(otherStationId)
                .orElseThrow(() -> new IllegalStateException("The demo seeded no station " + otherStationId))
                .uid();
        return federation.findPartners(stationId).stream()
                .filter(partner -> otherUid.equals(partner.partnerStationId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Station " + stationId + " is no partner of station " + otherStationId));
    }

    /** One member of a station, named by the address of their account, as an audience of its own. */
    private RestrictionAudience person(int stationId, String email) {
        return new RestrictionAudience(
                List.of(), List.of(), List.of(), List.of(memberId(stationId, email)), RestrictionMode.OR);
    }

    private int memberId(int stationId, String email) {
        var account = accounts.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("The demo seeded no account " + email));
        return members.findByStationAndAccount(stationId, account.id())
                .orElseThrow(() -> new IllegalStateException(email + " is no member of station " + stationId))
                .id();
    }
}
