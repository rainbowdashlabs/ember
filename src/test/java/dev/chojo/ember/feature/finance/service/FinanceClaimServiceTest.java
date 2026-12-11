/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimDirection;
import dev.chojo.ember.feature.finance.entity.ClaimReleaseKind;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.PaymentReference;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimEntry;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSync;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCollectedPayment;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.feature.finance.service.ChangeLogAssertions.assertDeletedCopy;
import static dev.chojo.ember.feature.finance.service.ChangeLogAssertions.number;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Claims of dues: one per entry, following its plan until something is paid on it, its state read off its payments
 * and releases, paid and taken back through the claim service with every step in the change log, and its reference
 * unique on its account.
 */
class FinanceClaimServiceTest extends RepositoryTestBase {
    private static final LocalDate DUE = LocalDate.of(2027, 3, 31);
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private static final long AMOUNT = 6000L;
    private static final FinanceDuesRepository duesRepo = new FinanceDuesRepository();
    private static final FinanceFundRepository fundRepo = new FinanceFundRepository();
    private static final FinanceChangeRepository changeRepo = new FinanceChangeRepository();
    private static FinanceDuesService dues;
    private static FinanceClaimService claims;
    private static FinanceBookingService bookingService;
    private static FinanceCategoryService categories;
    private static FinanceBookingRepository bookingRepo;

    private static Station station;
    private static Account keeperAccount;
    private static Account adultAccount;
    private static Account youthAccount;
    private static Account seniorAccount;
    private static Account longNamedAccount;
    private static StationMember keeper;
    private static StationMember adult;
    private static StationMember youth;
    private static StationMember senior;
    private static int holderId;
    private static FinanceAccount account;
    private static FinanceAccount otherAccount;
    private static FinanceCategory fees;
    private static FinanceCategory courses;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        bookingRepo = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var holders = new FinanceHolderRepository();
        var access = new FinanceAccessService(accounts, fundRepo, restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver);
        bookingService = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                duesRepo,
                access,
                payees,
                fundRepo,
                stationRepo);
        dues = new FinanceDuesService(
                duesRepo,
                new FinanceInvoiceRepository(),
                access,
                accounts,
                holders,
                categoryRepo,
                bookingService,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                new DomainEventBus(Set.of()));
        claims = claimService(bookingService);
        var setup = new FinanceSetupService(
                holders,
                accounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                new FinanceInvoiceRepository(),
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Claim Station");
        keeperAccount = accountRepo.create("claim-keeper@test.com", "Doris", "Keeper");
        adultAccount = accountRepo.create("claim-adult@test.com", "Dieter", "Adult");
        youthAccount = accountRepo.create("claim-youth@test.com", "Dana", "Youth");
        seniorAccount = accountRepo.create("claim-senior@test.com", "Sigrid", "Senior");
        longNamedAccount = accountRepo.create(
                "claim-long@test.com", "Maximiliane-Friederike Josephine", "von Hohenzollern-Sigmaringen-Wittelsbach");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        adult = stationMemberRepo.create(station.id(), adultAccount.id());
        youth = stationMemberRepo.create(station.id(), youthAccount.id());
        senior = stationMemberRepo.create(station.id(), seniorAccount.id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        holderId = holder.id();
        account = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Girokonto", AccountKind.BANK, null, null, null, false),
                        payers(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        otherAccount = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false),
                        payers(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        fees = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        courses = categories.create(station.id(), new CategoryDraft(null, "Lehrgänge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(adultAccount.id());
        accountRepo.delete(youthAccount.id());
        accountRepo.delete(seniorAccount.id());
        accountRepo.delete(longNamedAccount.id());
    }

    /**
     * Creating dues gives every entry exactly one claim, on the plan's account, fund and category, named after the
     * plan, due on its day, and carrying the entry's reference.
     */
    @Test
    void everyEntryOwnsOneClaimAfterItsPlan() {
        var repo = new FinanceClaimRepository();
        int owedBefore = repo.countOwedBy(station.id(), List.of(adult.id(), youth.id()));
        var plan = plan("Beitrag Anlage", adult, youth);
        assertEquals(owedBefore + 2, repo.countOwedBy(station.id(), List.of(adult.id(), youth.id())));
        assertEquals(0, repo.countOwedBy(station.id(), List.of()));
        var entries = dues.entries(session(keeper), plan);

        assertEquals(2, entries.size());
        assertEquals(2, claimCountOf(plan));
        for (var entry : entries) {
            var claim = claims.ofDuesEntry(entry.id());
            assertEquals(station.id(), claim.stationId());
            assertEquals(Integer.valueOf(entry.id()), claim.duesEntryId());
            assertEquals(ClaimDirection.RECEIVABLE, claim.direction());
            assertEquals(Integer.valueOf(account.id()), claim.accountId());
            assertNotNull(claim.fundId());
            assertEquals(plan.fundId(), claim.fundId());
            assertEquals(Integer.valueOf(fees.id()), claim.categoryId());
            assertEquals("Beitrag Anlage", claim.label());
            assertEquals(DUE, claim.dueOn());
            assertEquals(Long.valueOf(AMOUNT), claim.amountCents());
            assertEquals(entry.memberId(), claim.memberId());
            assertNotNull(claim.reference());
            assertEquals(entry.reference(), claim.reference());
            assertEquals(claim.reference() + " Beitrag Anlage " + claim.partyName(), claim.purpose());
            assertEquals(ClaimState.OPEN, claim.state());
            assertEquals(0, claim.paidCents());
        }
    }

    /**
     * A claim is open until its payments reach its amount, open again once a payment is taken back, and released
     * when the dues are waived or the member is no longer signed up.
     */
    @Test
    void theStateFollowsPaymentsAndReleases() {
        var plan = plan("Beitrag Stand", adult, youth, senior);
        var entries = dues.entries(session(keeper), plan);
        var paid = claimOf(entries, adult);

        var first = claims.payOn(actor(), kept(), paid.id(), 2000L, DAY, null);
        assertState(paid, ClaimState.OPEN, 2000);
        claims.payOn(actor(), kept(), paid.id(), null, DAY, null);
        assertState(paid, ClaimState.SETTLED, AMOUNT);
        claims.undoOn(actor(), reread(paid), first.id());
        assertState(paid, ClaimState.OPEN, AMOUNT - 2000);

        dues.waive(session(keeper), entryOf(entries, youth), "Ehrenmitglied");
        var waived = reread(claimOf(entries, youth));
        assertEquals(ClaimState.RELEASED, waived.state());
        assertEquals(ClaimReleaseKind.WAIVED, waived.releaseKind());
        assertEquals("Ehrenmitglied", waived.releaseNote());

        claims.release(actor(), claimOf(entries, senior), ClaimReleaseKind.UNREGISTERED, "");
        var unregistered = reread(claimOf(entries, senior));
        assertEquals(ClaimState.RELEASED, unregistered.state());
        assertEquals(ClaimReleaseKind.UNREGISTERED, unregistered.releaseKind());
        claims.reopen(actor(), unregistered);
        assertEquals(ClaimState.OPEN, reread(unregistered).state());
    }

    /**
     * A payment takes the open rest when no amount is given, the station's today when no day is given, and the
     * reference, the plan's name and the member as its purpose; it is recorded as the claim being paid.
     */
    @Test
    void aPaymentTakesWhatIsLeftByDefault() {
        var plan = plan("Beitrag Rest", adult, youth);
        var entries = dues.entries(session(keeper), plan);
        var whole = claimOf(entries, adult);
        var part = claimOf(entries, youth);

        var rest = claims.payOn(actor(), kept(), whole.id(), null, DAY, null);
        var today = claims.payOn(actor(), kept(), part.id(), 1000L, null, null);
        var named = claims.payOn(actor(), kept(), part.id(), 500L, DAY, "Überweisung Dana");

        assertEquals(AMOUNT, rest.amountCents());
        assertEquals(DAY, rest.bookedOn());
        assertEquals(whole.reference() + " Beitrag Rest " + whole.partyName(), rest.purpose());
        assertEquals(Integer.valueOf(fees.id()), rest.categoryId());
        assertEquals(whole.fundId(), rest.fundId());
        assertEquals(adult.id(), rest.memberId());
        assertEquals(StationFormat.today(stationRepo.findById(station.id()).orElseThrow()), today.bookedOn());
        assertEquals("Überweisung Dana", named.purpose());
        assertEquals(1500, reread(part).paidCents());

        var paidEntries = changesOf(whole, ChangeAction.PAID);
        assertEquals(1, paidEntries.size(), paidEntries::toString);
        var entry = paidEntries.getFirst();
        assertEquals(ChangeActorKind.MEMBER, entry.actorKind());
        assertEquals(nameOf(keeper), entry.actorName());
        assertEquals(Integer.valueOf(account.id()), entry.accountId());
        assertEquals(AMOUNT, number(Objects.requireNonNull(entry.after()), "amountCents"));
        assertEquals(DAY.toString(), entry.after().get("bookedOn"));
        assertTrue(entry.label().startsWith(whole.reference()), entry.label());
        assertEquals(2, changesOf(part, ChangeAction.PAID).size());
    }

    /** More than is left, nothing at all, and a claim that is not open are refused. */
    @Test
    void aPaymentStaysWithinAnOpenClaim() {
        var plan = plan("Beitrag Grenze", adult, youth);
        var entries = dues.entries(session(keeper), plan);
        var open = claimOf(entries, adult);
        var waived = claimOf(entries, youth);
        dues.waive(session(keeper), entryOf(entries, youth), null);

        assertRefused(
                FinanceRefusal.DUES_OVERPAID, () -> claims.payOn(actor(), kept(), open.id(), AMOUNT + 1, DAY, null));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE,
                () -> claims.payOn(actor(), kept(), open.id(), 0L, DAY, null));
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> claims.payOn(actor(), kept(), waived.id(), 100L, DAY, null));
        claims.payOn(actor(), kept(), open.id(), null, DAY, null);
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> claims.payOn(actor(), kept(), open.id(), 1L, DAY, null));
        assertEquals(AMOUNT, reread(open).paidCents());
    }

    /**
     * Taking a payment back removes its booking, keeps a full copy of it and records the undo; a booking paying
     * another claim is refused.
     */
    @Test
    void anUndonePaymentGoesWithItsBooking() {
        var plan = plan("Beitrag Zurück", adult, youth);
        var entries = dues.entries(session(keeper), plan);
        var mine = claimOf(entries, adult);
        var other = claimOf(entries, youth);
        var booking = claims.payOn(actor(), kept(), mine.id(), 2500L, DAY, null);
        var foreign = claims.payOn(actor(), kept(), other.id(), 1000L, DAY, null);

        assertRefused(FinanceRefusal.BOOKING_NOT_HERE, () -> claims.undoOn(actor(), mine, foreign.id()));
        claims.undoOn(actor(), mine, booking.id());

        assertTrue(bookingRepo.findById(booking.id()).isEmpty());
        assertTrue(bookingRepo.findById(foreign.id()).isPresent());
        assertEquals(0, reread(mine).paidCents());
        var undone = changesOf(mine, ChangeAction.PAYMENT_UNDONE);
        assertEquals(1, undone.size(), undone::toString);
        assertEquals(nameOf(keeper), undone.getFirst().actorName());
        assertEquals(
                booking.id(), number(Objects.requireNonNull(undone.getFirst().before()), "bookingId"));
        assertDeletedCopy(booking, nameOf(keeper));
    }

    /**
     * A plan given another category, name or fund takes along the claims nothing was paid on; a claim with a payment
     * stays where it was paid.
     */
    @Test
    void aChangedPlanMovesOnlyClaimsWithoutPayments() {
        var plan = plan("Beitrag Umzug", adult, youth);
        var entries = dues.entries(session(keeper), plan);
        var paid = claimOf(entries, adult);
        var unpaid = claimOf(entries, youth);
        claims.payOn(actor(), kept(), paid.id(), 1000L, DAY, null);
        var otherFund = fundRepo.create(account.id(), holderId, "Lehrgangskasse " + plan.id(), 0);

        dues.update(session(keeper), plan, new DuesPlanDraft(courses.id(), "Lehrgang", 2027, AMOUNT, DUE, List.of()));
        duesRepo.setFund(plan.id(), otherFund.id());

        var moved = reread(unpaid);
        assertEquals(Integer.valueOf(courses.id()), moved.categoryId());
        assertEquals("Lehrgang", moved.label());
        assertEquals(Integer.valueOf(otherFund.id()), moved.fundId());
        assertEquals(Integer.valueOf(account.id()), moved.accountId());
        var kept = reread(paid);
        assertEquals(Integer.valueOf(fees.id()), kept.categoryId());
        assertEquals("Beitrag Umzug", kept.label());
        assertEquals(paid.fundId(), kept.fundId());
    }

    /** Payments a partner station reports count like the station's own, once each, until the partner takes them. */
    @Test
    void reportedPaymentsCount() {
        var plan = plan("Beitrag Partner", adult);
        var entry = entryOf(dues.entries(session(keeper), plan), adult);
        var claim = claims.ofDuesEntry(entry.id());

        duesRepo.addReportedPayment(entry.id(), 71, 2500L, DAY);
        assertState(claim, ClaimState.OPEN, 2500);
        duesRepo.addReportedPayment(entry.id(), 71, 2500L, DAY);
        assertState(claim, ClaimState.OPEN, 2500);
        duesRepo.addReportedPayment(entry.id(), 72, 3500L, DAY);
        assertState(claim, ClaimState.SETTLED, AMOUNT);
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> claims.payOn(actor(), kept(), claim.id(), 1L, DAY, null));

        assertTrue(duesRepo.removeReportedPayment(entry.id(), 72));
        assertFalse(duesRepo.removeReportedPayment(entry.id(), 72));
        assertState(claim, ClaimState.OPEN, 2500);
        assertEquals(2500, reread(entry).paidCents());
    }

    /** A reference is taken once per account: a second claim with it does not get stored, a fresh one does. */
    @Test
    void aReferenceIsUniquePerAccount() {
        var plan = plan("Beitrag Eindeutig", adult);
        var taken = claims.ofDuesEntry(
                entryOf(dues.entries(session(keeper), plan), adult).id());
        var reference = Objects.requireNonNull(taken.reference());

        assertThrows(RuntimeException.class, () -> insertClaim(plan, youth, reference, ClaimDirection.RECEIVABLE));
        assertFalse(duesRepo.findEntryOf(plan.id(), youth.id()).isPresent());
        insertClaim(plan, senior, reference + "X", ClaimDirection.RECEIVABLE);
        assertEquals(2, claimCountOf(plan));
    }

    private static void insertClaim(
            FinanceDuesPlan plan, StationMember who, String reference, ClaimDirection direction) {
        query("""
                WITH entry AS (
                    INSERT INTO finance_dues_entry(plan_id, member_id, member_name, minimum_cents)
                    VALUES (:plan_id, :member_id, 'Test', 100)
                    RETURNING id)
                INSERT INTO finance_claim(station_id, dues_entry_id, direction, account_id, fund_id, category_id,
                                          amount_cents, member_id, reference)
                SELECT :station_id, entry.id, :direction, :account_id, :fund_id, :category_id, 100, :member_id,
                       :reference
                FROM entry;""")
                .single(call().bind("plan_id", plan.id())
                        .bind("member_id", who.id())
                        .bind("station_id", station.id())
                        .bind("account_id", account.id())
                        .bind("fund_id", plan.fundId())
                        .bind("category_id", fees.id())
                        .bind("reference", reference)
                        .bind("direction", direction.name()))
                .insert();
    }

    /**
     * A purpose that would run past what a booking takes is cut to that length, the same way the dues show it, and
     * a payment without a purpose of its own books with it.
     */
    @Test
    void aLongPurposeIsCutToWhatABookingTakes() {
        var longNamed = stationMemberRepo.create(station.id(), longNamedAccount.id());
        String name =
                "Jahresbeitrag des Fördervereins der Freiwilligen Feuerwehr Musterstadt, Abteilung Jugendfeuerwehr";
        var plan = plan(name, longNamed);
        var entry = entryOf(dues.entries(session(keeper), plan), longNamed);
        var claim = claims.ofDuesEntry(entry.id());
        String uncut = claim.reference() + " " + name + " " + entry.memberName();

        assertTrue(name.length() >= 90 && name.length() <= 100, () -> String.valueOf(name.length()));
        assertTrue(uncut.length() > 140, () -> String.valueOf(uncut.length()));
        assertEquals(140, claim.purpose().length());
        assertEquals(uncut.substring(0, 140), claim.purpose());
        assertEquals(FinanceDuesService.purposeOf(entry), claim.purpose());

        var booking = claims.payOn(actor(), kept(), claim.id(), null, DAY, null);

        assertEquals(claim.purpose(), booking.purpose());
        assertEquals(ClaimState.SETTLED, reread(claim).state());
    }

    /** A claim of dues is always money coming in: one paid out is not stored. */
    @Test
    void aDuesClaimIsNeverPayable() {
        var plan = plan("Beitrag Richtung", adult);
        String reference = "RICHTUNG-" + plan.id();

        assertThrows(RuntimeException.class, () -> insertClaim(plan, youth, reference, ClaimDirection.PAYABLE));
        assertFalse(duesRepo.findEntryOf(plan.id(), youth.id()).isPresent());
    }

    /** A payment is refused on an account the claim is not on, and from a caller who only reads the account. */
    @Test
    void aPaymentNeedsTheClaimsAccountAndItsBooks() {
        var claim = claimOf(dues.entries(session(keeper), plan("Beitrag Konto", adult)), adult);

        assertRefused(
                FinanceRefusal.DUES_ENTRY_NOT_HERE,
                () -> claims.payOn(
                        actor(),
                        new ReadableAccount(otherAccount, AccountAccess.BOOKKEEPER),
                        claim.id(),
                        100L,
                        DAY,
                        null));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> claims.payOn(
                        actor(), new ReadableAccount(account, AccountAccess.VIEWER), claim.id(), 100L, DAY, null));
        assertEquals(0, reread(claim).paidCents());
        assertTrue(changesOf(claim, ChangeAction.PAID).isEmpty());
    }

    /**
     * The purpose follows a renamed plan and a redrawn reference while nothing is paid on the claim; once something
     * is paid it stays as it was paid.
     */
    @Test
    void thePurposeFollowsTheClaimUntilSomethingIsPaid() {
        var plan = plan("Beitrag Alt", adult, youth);
        var entries = dues.entries(session(keeper), plan);
        var paid = claimOf(entries, adult);
        var unpaid = claimOf(entries, youth);
        claims.payOn(actor(), kept(), paid.id(), 1000L, DAY, null);

        dues.update(session(keeper), plan, new DuesPlanDraft(fees.id(), "Beitrag Neu", 2027, AMOUNT, DUE, List.of()));
        var renamed = reread(unpaid);
        assertEquals(renamed.reference() + " Beitrag Neu " + renamed.partyName(), renamed.purpose());
        assertEquals(paid.purpose(), reread(paid).purpose());

        duesRepo.redrawReference(plan.id(), entryOf(entries, youth).id());
        duesRepo.redrawReference(plan.id(), entryOf(entries, adult).id());
        var redrawn = reread(unpaid);
        assertFalse(Objects.equals(renamed.reference(), redrawn.reference()));
        assertEquals(redrawn.reference() + " Beitrag Neu " + redrawn.partyName(), redrawn.purpose());
        assertEquals(paid.purpose(), reread(paid).purpose());
    }

    /** Waiving dues and owing them again are recorded on the claim. */
    @Test
    void waivingAndUnwaivingAreRecordedOnTheClaim() {
        var entries = dues.entries(session(keeper), plan("Beitrag Erlass", adult));
        var claim = claimOf(entries, adult);

        var waived = dues.waive(session(keeper), entryOf(entries, adult), "Ehrenmitglied");
        dues.unwaive(session(keeper), waived);

        for (var action : List.of(ChangeAction.RELEASED, ChangeAction.REOPENED)) {
            var recorded = changesOf(claim, action);
            assertEquals(1, recorded.size(), () -> action + " " + recorded);
            assertEquals(Integer.valueOf(claim.id()), recorded.getFirst().subjectId());
            assertEquals(ChangeSubject.CLAIM, recorded.getFirst().subject());
            assertEquals(nameOf(keeper), recorded.getFirst().actorName());
        }
        assertEquals(ClaimState.OPEN, reread(claim).state());
    }

    private static int claimCountOf(FinanceDuesPlan plan) {
        return query("""
                        SELECT count(*) AS claims
                        FROM finance_claim c JOIN finance_dues_entry e ON e.id = c.dues_entry_id
                        WHERE e.plan_id = :plan_id;""")
                .single(call().bind("plan_id", plan.id()))
                .map(row -> row.getInt("claims"))
                .first()
                .orElseThrow();
    }

    /**
     * Only an open claim is let go and only a released one is owed again; the amount never goes below what was paid,
     * and each change is recorded on the claim.
     */
    @Test
    void releaseReopenAndAmountFollowTheirRules() {
        var plan = plan("Beitrag Regeln", adult, youth);
        var entries = dues.entries(session(keeper), plan);
        var claim = claimOf(entries, adult);

        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> claims.reopen(actor(), claim));
        claims.release(actor(), claim, ClaimReleaseKind.WAIVED, "Ehrenamt");
        assertRefused(
                FinanceRefusal.DUES_NOT_OPEN,
                () -> claims.release(actor(), reread(claim), ClaimReleaseKind.WAIVED, ""));
        claims.reopen(actor(), reread(claim));
        assertState(claim, ClaimState.OPEN, 0);
        assertEquals(1, changesOf(claim, ChangeAction.RELEASED).size());
        assertEquals(1, changesOf(claim, ChangeAction.REOPENED).size());

        claims.payOn(actor(), kept(), claim.id(), 2000L, DAY, null);
        assertRefused(FinanceRefusal.DUES_BELOW_PAID, () -> claims.changeAmount(actor(), reread(claim), 1999L));
        claims.changeAmount(actor(), reread(claim), 4000L);
        assertEquals(4000L, reread(claim).amountCents());
        assertEquals(1, changesOf(claim, ChangeAction.CHANGED).size());
    }

    /**
     * A category is usable for money going its way or both ways, of the station only, and archived only where it is
     * the one kept from before; a category going the other way is refused with the caller's own refusal.
     */
    @Test
    void aCategoryIsUsableOnlyItsWayAndOpen() {
        var expense = categories.create(station.id(), new CategoryDraft(null, "Material", CategoryDirection.EXPENSE));
        var both = categories.create(station.id(), new CategoryDraft(null, "Allerlei", CategoryDirection.BOTH));
        var archived = categories.create(station.id(), new CategoryDraft(null, "Altlast", CategoryDirection.INCOME));
        new FinanceCategoryRepository().setArchived(archived.id(), true);
        var elsewhere = stationRepo.create("Finance Category Elsewhere");
        try {
            assertEquals(
                    both.id(),
                    categories
                            .requireUsable(
                                    station.id(),
                                    both.id(),
                                    CategoryDirection.INCOME,
                                    null,
                                    FinanceRefusal.BOOKING_CATEGORY_DIRECTION)
                            .id());
            assertRefused(
                    FinanceRefusal.INVOICE_CATEGORY_DIRECTION,
                    () -> categories.requireUsable(
                            station.id(),
                            expense.id(),
                            CategoryDirection.INCOME,
                            null,
                            FinanceRefusal.INVOICE_CATEGORY_DIRECTION));
            assertRefused(
                    FinanceRefusal.BOOKING_CATEGORY_ARCHIVED,
                    () -> categories.requireUsable(
                            station.id(),
                            archived.id(),
                            CategoryDirection.INCOME,
                            null,
                            FinanceRefusal.BOOKING_CATEGORY_DIRECTION));
            assertEquals(
                    archived.id(),
                    categories
                            .requireUsable(
                                    station.id(),
                                    archived.id(),
                                    CategoryDirection.INCOME,
                                    archived.id(),
                                    FinanceRefusal.BOOKING_CATEGORY_DIRECTION)
                            .id());
            assertRefused(
                    FinanceRefusal.CATEGORY_NOT_HERE,
                    () -> categories.requireUsable(
                            elsewhere.id(),
                            fees.id(),
                            CategoryDirection.INCOME,
                            null,
                            FinanceRefusal.BOOKING_CATEGORY_DIRECTION));
        } finally {
            stationRepo.delete(elsewhere.id());
        }
    }

    /**
     * A partner station's dues are copied as claims and paid like any; every payment and undo is reported in order,
     * a report waits while the partner cannot be reached and is not lost when the partner stops sending the dues; a
     * copy the partner stops sending goes without payments, is let go when paid in part, and stays settled when paid
     * in full.
     */
    @Test
    void partnerCopiesReportTheirPaymentsInOrder() {
        var partner = new FederationRepository().createPartner(station.id(), UUID.randomUUID(), null, null, null);
        var transport = mock(FederationTransport.class);
        var copies = partnerClaims(bookingService, transport);
        var random = new Random(7);
        String unpaid = PaymentReference.draw(PaymentReference.DUES, random);
        String part = PaymentReference.draw(PaymentReference.DUES, random);
        String full = PaymentReference.draw(PaymentReference.DUES, random);
        copies.sync(
                partner.id(),
                account,
                null,
                7,
                new RemoteClaimSync(
                        fees.id(),
                        "Zeltlager",
                        List.of(
                                new RemoteClaimEntry(70, unpaid, 3_000, ""),
                                new RemoteClaimEntry(71, part, 3_000, ""),
                                new RemoteClaimEntry(72, full, 3_000, ""))));
        var repo = new FinanceClaimRepository();
        doThrow(new IllegalStateException("partner down")).when(transport).deliver(any(), any(), any());

        var paid =
                copies.payCopy(actor(), kept(), repo.findCopy(partner.id(), 70).orElseThrow(), null, DAY, null);
        copies.payCopy(actor(), kept(), repo.findCopy(partner.id(), 71).orElseThrow(), 1_000L, DAY, null);
        copies.payCopy(actor(), kept(), repo.findCopy(partner.id(), 72).orElseThrow(), null, DAY, null);
        copies.undoCopy(actor(), kept(), repo.findCopy(partner.id(), 70).orElseThrow(), paid.id());
        copies.sync(partner.id(), account, null, 7, new RemoteClaimSync(fees.id(), "Zeltlager", List.of()));

        assertTrue(repo.findCopy(partner.id(), 70).isEmpty(), "a copy without payments goes");
        assertEquals(
                ClaimReleaseKind.CANCELLED,
                repo.findCopy(partner.id(), 71).orElseThrow().releaseKind());
        assertEquals(
                ClaimState.SETTLED,
                repo.findCopy(partner.id(), 72).orElseThrow().state());
        assertEquals(
                4,
                repo.pendingReports().stream()
                        .filter(r -> r.partnerId() == partner.id())
                        .count());

        reset(transport);
        copies.report();
        var sent = ArgumentCaptor.forClass(Object.class);
        verify(transport, times(4)).deliver(any(), any(), sent.capture());
        var first = (RemoteCollectedPayment) sent.getAllValues().getFirst();
        var undone = (RemoteCollectedPayment) sent.getAllValues().get(3);
        assertEquals(70, first.entryId());
        assertFalse(first.undone());
        assertEquals(70, undone.entryId());
        assertTrue(undone.undone());
        assertTrue(repo.pendingReports().stream().noneMatch(r -> r.partnerId() == partner.id()));
    }

    private static void assertState(FinanceClaim claim, ClaimState state, long paidCents) {
        var current = reread(claim);
        assertEquals(state, current.state());
        assertEquals(paidCents, current.paidCents());
    }

    private static List<FinanceChange> changesOf(FinanceClaim claim, ChangeAction action) {
        return changeRepo.ofSubject(station.id(), ChangeSubject.CLAIM, claim.id()).stream()
                .filter(change -> change.action() == action)
                .toList();
    }

    private static FinanceDuesPlan plan(String name, StationMember... members) {
        return dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), name, 2027, AMOUNT, DUE, List.of()),
                payers(members));
    }

    private static FinanceDuesEntry entryOf(List<FinanceDuesEntry> entries, StationMember who) {
        return entries.stream()
                .filter(entry -> entry.memberId() != null && entry.memberId() == who.id())
                .findFirst()
                .orElseThrow();
    }

    private static FinanceClaim claimOf(List<FinanceDuesEntry> entries, StationMember who) {
        return claims.ofDuesEntry(entryOf(entries, who).id());
    }

    private static FinanceClaim reread(FinanceClaim claim) {
        return claims.ofDuesEntry(Objects.requireNonNull(claim.duesEntryId()));
    }

    private static FinanceDuesEntry reread(FinanceDuesEntry entry) {
        return duesRepo.findEntry(station.id(), entry.id()).orElseThrow();
    }

    private static ReadableAccount kept() {
        return new ReadableAccount(account, AccountAccess.BOOKKEEPER);
    }

    private static ChangeActor actor() {
        return ChangeActor.of(session(keeper));
    }

    private static String nameOf(StationMember who) {
        return ChangeLogAssertions.actorName(session(who));
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience payers(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                Arrays.stream(members).map(StationMember::id).toList(),
                RestrictionMode.OR);
    }
}
