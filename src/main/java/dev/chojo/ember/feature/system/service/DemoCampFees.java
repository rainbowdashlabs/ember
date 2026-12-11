/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.checklist.service.ChecklistService;
import dev.chojo.ember.feature.checklist.service.ChecklistService.ColumnSpec;
import dev.chojo.ember.feature.checklist.service.ChecklistService.FilterSpec;
import dev.chojo.ember.feature.checklist.service.ChecklistService.OccurrenceSpec;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationRepository;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.FederationPartner.FederationStatus;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.finance.service.PartnerSignUpBillingService;
import dev.chojo.ember.feature.finance.service.PartnerSignUpBillingService.CollectiveInvoiceRequest;
import dev.chojo.ember.feature.finance.service.PartnerSignUpBillingService.CollectivePosition;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * The participation fee of the demo's summer camp, asked by the youth warden of whoever signed up for the camp.
 *
 * <p>Four of the advanced youth members sign up and are accepted. The youth warden runs appointments and keeps the books
 * of the youth fund on the giro account, so she asks the fee into that fund; the treasurer, who holds no right to edit
 * appointments, keeps the books of the whole account and takes the payments: the first camper paid in full, the second
 * in part, the others still owe it. The treasurer also keeps the camp's
 * checklist, which follows its sign-ups and whose column "Bezahlt" is tied to the fee, so it ticks whoever paid in full;
 * she is granted to manage checklists for it, since tying a column takes managing checklists and reading the fee. The members of the station's
 * federation partner sign up as well, and the treasurer bills the partner for them with one collective invoice.
 *
 * <p>A camp that a fee follows already is left as it is, so seeding twice leaves one fee, one checklist and one
 * collective invoice.
 */
@Singleton
public class DemoCampFees {
    private static final Logger log = LoggerFactory.getLogger(DemoCampFees.class);

    /** What the camp's fee is called. */
    static final String FEE = "Teilnahmebeitrag Zeltlager";

    /** The column of the camp's checklist the fee ticks. */
    static final String PAID_COLUMN = "Bezahlt";

    /** How many of the station's advanced youth members go to the camp. */
    static final int CAMPERS = 4;

    private static final long FEE_CENTS = 9_500;
    private static final String PARTNER_ADDRESS = "Wehrstraße 3\n12346 Nachbarort";

    private final FinanceDuesService dues;
    private final EventDuesService eventDues;
    private final PartnerSignUpBillingService billing;
    private final ChecklistService checklists;
    private final EventRegistrationRepository registrations;
    private final EventFederationRepository eventFederation;
    private final FederationRepository federation;
    private final StationRepository stations;
    private final StationMemberRepository members;
    private final FinanceCategoryRepository categories;
    private final FinanceFundRepository funds;
    private final DemoSessions sessions;

    @Inject
    public DemoCampFees(
            FinanceDuesService dues,
            EventDuesService eventDues,
            PartnerSignUpBillingService billing,
            ChecklistService checklists,
            EventRegistrationRepository registrations,
            EventFederationRepository eventFederation,
            FederationRepository federation,
            StationRepository stations,
            StationMemberRepository members,
            FinanceCategoryRepository categories,
            FinanceFundRepository funds,
            DemoSessions sessions) {
        this.dues = dues;
        this.eventDues = eventDues;
        this.billing = billing;
        this.checklists = checklists;
        this.registrations = registrations;
        this.eventFederation = eventFederation;
        this.federation = federation;
        this.stations = stations;
        this.members = members;
        this.categories = categories;
        this.funds = funds;
        this.sessions = sessions;
    }

    /**
     * Asks the camp's fee of its campers into the youth fund of the giro account, with a full and a part payment,
     * ties the camp's checklist to it and bills the partner's campers collectively, unless a fee follows the camp
     * already. A station whose giro account has no youth fund, or whose youth warden runs no appointments, asks none.
     *
     * @param station    the demo station
     * @param warden     the youth warden, who runs appointments and keeps the books of the youth fund
     * @param keeper     whoever keeps the books of the whole giro account
     * @param camp       the summer camp
     * @param day        the camp's date, in the station's time zone
     * @param giroId     the giro account the fee is paid into
     * @param categoryId the camp's category of income
     */
    void collect(
            DemoStationContext station,
            StationMember warden,
            StationMember keeper,
            StationEvent camp,
            LocalDate day,
            int giroId,
            int categoryId) {
        members.findPermissionByName(StationPermission.CHECKLIST_MANAGE)
                .ifPresent(permission -> members.grantPermission(keeper.id(), permission.id()));
        var treasurer = sessions.of(station.station(), keeper.id());
        if (!dues.plansFollowing(treasurer, camp.id(), day).isEmpty()) return;
        var organiser = sessions.of(station.station(), warden.id());
        var youthFund = funds.findByAccount(giroId).stream()
                .filter(fund -> DemoFinanceSeeder.YOUTH_CASH_FUND.equals(fund.name()))
                .map(FinanceFund::id)
                .findFirst();
        if (youthFund.isEmpty() || !organiser.hasPermission(StationPermission.EVENT_EDIT)) {
            log.info("Demo: The youth warden of station {} asks no camp fee", station.stationId());
            return;
        }
        signUpCampers(station, camp, day);
        var plan = eventDues.createFor(
                organiser,
                FinanceDuesService.DuesTarget.own(giroId),
                new DuesPlanDraft(
                        categoryId,
                        FEE,
                        categories.settings(station.stationId()).yearOf(day).year(),
                        FEE_CENTS,
                        day.minusWeeks(4),
                        List.of(),
                        false,
                        youthFund.get()),
                camp.id(),
                day);
        payFirstCampers(station, treasurer, plan);
        tieChecklist(station, treasurer, camp, day, plan);
        billPartner(station, treasurer, camp, day, plan);
        log.info("Demo: The summer camp of station {} asks fee {} of its campers", station.stationId(), plan.id());
    }

    private void signUpCampers(DemoStationContext station, StationEvent camp, LocalDate day) {
        for (var camper :
                station.members().fortgeschritten().stream().limit(CAMPERS).toList()) {
            if (registrations.findOne(camp.id(), camper.id(), day).isPresent()) continue;
            registrations.create(camp.id(), camper.id(), day, RegistrationStatus.ACCEPTED, null);
        }
    }

    /** The first camper paid the fee in full, the second half of it. */
    private void payFirstCampers(DemoStationContext station, StationSession treasurer, FinanceDuesPlan plan) {
        var today = StationFormat.today(station.station());
        var entries = dues.entries(treasurer, plan).stream()
                .sorted(Comparator.comparingInt(FinanceDuesEntry::id))
                .toList();
        if (!entries.isEmpty()) dues.pay(treasurer, entries.getFirst(), today, null, null);
        if (entries.size() > 1) {
            var second = entries.get(1);
            dues.pay(treasurer, second, today, second.amountCents() / 2, null);
        }
    }

    /**
     * The camp's checklist, following its sign-ups, with a column ticked by hand first and then the column the fee
     * ticks, so the first cell of the newest checklist stays one a person ticks. Its keeper manages checklists and
     * reads the fee, as anybody tying a column has to.
     */
    private void tieChecklist(
            DemoStationContext station,
            StationSession treasurer,
            StationEvent camp,
            LocalDate day,
            FinanceDuesPlan plan) {
        if (!treasurer.hasPermission(StationPermission.CHECKLIST_MANAGE)) {
            log.info("Demo: The treasurer of station {} manages no checklists, the camp has none", station.stationId());
            return;
        }
        var checklist = checklists.create(
                station.stationId(),
                DemoFinanceLinksSeeder.CAMP,
                "Teilnahmebeitrag und Einverständniserklärung der Eltern",
                RestrictionMode.AND,
                List.of(
                        new ColumnSpec("Einverständnis", "Einverständniserklärung abgegeben"),
                        new ColumnSpec(PAID_COLUMN, "Teilnahmebeitrag vollständig bezahlt")),
                FilterSpec.empty(),
                new OccurrenceSpec(camp.id(), day),
                treasurer.member().id());
        var paid = checklists.findColumns(checklist.id()).stream()
                .filter(column -> PAID_COLUMN.equals(column.label()))
                .findFirst()
                .orElseThrow();
        checklists.tieColumn(paid, plan.id());
    }

    /**
     * The members of the station's federation partner sign up for the camp, which it shares with its partners, and
     * the treasurer bills the partner for them with one collective invoice to its address.
     */
    private void billPartner(
            DemoStationContext station,
            StationSession treasurer,
            StationEvent camp,
            LocalDate day,
            FinanceDuesPlan plan) {
        var partner = federation.findPartners(station.stationId()).stream()
                .filter(found -> found.status() == FederationStatus.ACTIVE && !found.clusterManaged())
                .findFirst();
        if (partner.isEmpty()) return;
        var campers = campersOf(partner.get());
        if (campers.isEmpty()) return;
        if (eventFederation.findShareByEvent(camp.id()).isEmpty()) {
            eventFederation.setShare(camp.id(), ShareScope.ALL_PARTNERS);
        }
        var positions = campers.stream()
                .map(camper -> {
                    eventFederation.cacheName(partner.get().id(), camper.uid(), camper.displayName());
                    var signUp = eventFederation.createRegistration(
                            camp.id(), partner.get().id(), camper.uid(), day, RegistrationStatus.ACCEPTED);
                    return new CollectivePosition(signUp.id(), null, plan.amountCents(), 0);
                })
                .toList();
        var today = StationFormat.today(station.station());
        billing.bill(
                treasurer,
                camp.id(),
                day,
                new CollectiveInvoiceRequest(
                        plan.id(), partner.get().id(), positions, PARTNER_ADDRESS, null, today.plusDays(14)));
    }

    /** The members of the partner station, who go to the camp as its guests. */
    private List<StationMember> campersOf(FederationPartner partner) {
        return stations.findByUid(partner.partnerStationId()).stream()
                .flatMap(found -> members.findByStationAndUserType(found.id(), StationUserType.MEMBER).stream())
                .filter(member -> !member.former())
                .toList();
    }
}
