/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.StorageRefusal;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository.Payees;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who reads the bank details of the address book and of members, and the record of who read them.
 *
 * <p>Whoever keeps the books of a whole account reads all of them. Whoever keeps the books of a fund only reads the
 * names of the address book and of the members with bank details, and the bank details, address, e-mail, note and
 * payment code of their payees only: the entries and members named as the party of a claim or a booking on a fund
 * whose books they keep. Each such read is recorded as viewed, so the bookkeepers of whole accounts see who saw whose
 * bank details, as are reads of where the member of a reimbursement a partner station forwarded here is paid to;
 * while the station is being moved to another installation, those reads are refused, so no read writes
 * into a station that is frozen. A recorded read is kept for two years, on the station's legitimate interest in
 * tracing misuse of bank details, and removed by a daily sweep after that.
 */
@Singleton
public class FinanceBankReads implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceBankReads.class);
    private static final Period READS_KEPT = Period.ofYears(2);
    private static final Duration SWEEP = Duration.ofHours(24);

    private final FinanceAccessService access;
    private final FinanceAddressBookRepository book;
    private final FinanceChangeLog changes;
    private final StationRepository stations;

    /**
     * Creates the reads.
     *
     * @param access   who keeps the books of what
     * @param book     the address book and the members' bank details
     * @param changes  the change log, which records the reads of fund bookkeepers
     * @param stations the stations, for whether one is frozen for a move
     */
    @Inject
    public FinanceBankReads(
            FinanceAccessService access,
            FinanceAddressBookRepository book,
            FinanceChangeLog changes,
            StationRepository stations) {
        this.access = access;
        this.book = book;
        this.changes = changes;
        this.stations = stations;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "finance-read-retention", Schedule.fixedDelay(Duration.ofMinutes(10), SWEEP), this::forgetOldReads));
    }

    /** Removes the recorded reads of bank details older than two years. */
    void forgetOldReads() {
        int removed = changes.forgetReadsBefore(
                ZonedDateTime.now(ZoneOffset.UTC).minus(READS_KEPT).toInstant());
        if (removed > 0) log.info("Removed {} recorded reads of bank details older than two years", removed);
    }

    /**
     * The address book of the caller's station: in full for whoever keeps the books of a whole account, by name only
     * for whoever keeps the books of a fund. For them a payee's IBAN reads empty and anybody else's as none, so the
     * page offers to open the bank details of payees only.
     *
     * @param session the caller, who keeps the books of an account or a fund
     * @return the entries, archived ones last
     */
    public List<Counterparty> counterparties(StationSession session) {
        var reader = readerOf(session);
        var all = book.findByStation(session.stationId());
        if (reader.whole()) return all;
        var payees = reader.payees().counterpartyIds();
        return all.stream()
                .map(entry -> named(entry, payees.contains(entry.id())))
                .toList();
    }

    /**
     * One address book entry in full: any for whoever keeps the books of a whole account, a payee for whoever keeps
     * the books of a fund, which is recorded.
     *
     * @param session      the caller
     * @param counterparty the entry, at the caller's station
     * @return the entry
     */
    public Counterparty counterparty(StationSession session, Counterparty counterparty) {
        requireCounterparty(session, counterparty, "details", false);
        return counterparty;
    }

    /**
     * Refuses a payment code to an address book entry the caller may not read in full, and records the read of a
     * fund bookkeeper.
     *
     * @param session      the caller
     * @param counterparty the entry, at the caller's station
     */
    public void requireCounterpartyCode(StationSession session, Counterparty counterparty) {
        requireCounterparty(session, counterparty, "paymentCode", true);
    }

    /**
     * The members' bank details of the caller's station: all of them for whoever keeps the books of a whole account,
     * the account holder's name of their payees for whoever keeps the books of a fund.
     *
     * @param session the caller, who keeps the books of an account or a fund
     * @return one entry per member with bank details the caller reads
     */
    public List<MemberBankDetails> memberBanks(StationSession session) {
        var reader = readerOf(session);
        var all = book.banksAt(session.stationId());
        if (reader.whole()) return all;
        return all.stream()
                .filter(bank -> reader.payees().memberIds().contains(bank.memberId()))
                .map(FinanceBankReads::named)
                .toList();
    }

    /**
     * One member's bank details: any member's for whoever keeps the books of a whole account, a payee's for whoever
     * keeps the books of a fund, which is recorded.
     *
     * @param session  the caller
     * @param memberId the member, at the caller's station
     * @return the details, empty when there are none
     */
    public Optional<MemberBankDetails> memberBank(StationSession session, int memberId) {
        var bank = book.bankOf(memberId);
        requireMember(
                session, memberId, bank.map(MemberBankDetails::accountHolder).orElse(null), "details", false);
        return bank;
    }

    /**
     * Refuses a payment code to a member the caller may not read the bank details of, and records the read of a fund
     * bookkeeper.
     *
     * @param session  the caller
     * @param memberId the member, at the caller's station
     */
    public void requireMemberCode(StationSession session, int memberId) {
        String holder =
                book.bankOf(memberId).map(MemberBankDetails::accountHolder).orElse(null);
        requireMember(session, memberId, holder, "paymentCode", true);
    }

    /**
     * Records that a fund bookkeeper drew the payment code of an invoice paid to a payee's bank details. The invoice
     * already proved its payee theirs; a reader who keeps the books of a whole account is not recorded.
     *
     * @param session        the caller
     * @param counterpartyId the address book entry the invoice is paid to, or null
     * @param memberId       the member the invoice is paid to, or null
     * @param label          the payee's name
     */
    public void invoiceCodeRead(
            StationSession session, @Nullable Integer counterpartyId, @Nullable Integer memberId, String label) {
        if (access.keepsWholeBooks(session)) return;
        if (counterpartyId != null) {
            recordRead(session, ChangeSubject.COUNTERPARTY, counterpartyId, null, label, "paymentCode");
        } else if (memberId != null) {
            recordRead(session, ChangeSubject.MEMBER_BANK, memberId, memberId, label, "paymentCode");
        }
    }

    /**
     * Records that somebody keeping the books of a fund only read where the member of a reimbursement a partner
     * station forwarded here is paid to; a reader who keeps the books of a whole account is not recorded.
     *
     * @param session         the caller
     * @param reimbursementId the reimbursement
     * @param label           the member's name
     * @param what            what was read: the details or the payment code
     */
    public void partnerPayeeRead(StationSession session, int reimbursementId, String label, String what) {
        if (access.keepsWholeBooks(session)) return;
        recordRead(session, ChangeSubject.REIMBURSEMENT, reimbursementId, null, label, what);
    }

    /**
     * Records that the people of a partner station a fund is shared with drew the payment code of an invoice paid to a
     * payee's bank details, as the partner station's read. Refused while the station is being moved.
     *
     * @param partner        the partner station's people
     * @param stationId      the station whose bank details were read
     * @param counterpartyId the address book entry the invoice is paid to, or null
     * @param memberId       the member the invoice is paid to, or null
     * @param label          the payee's name
     */
    public void partnerInvoiceCodeRead(
            ChangeActor partner,
            int stationId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            String label) {
        if (counterpartyId != null) {
            recordRead(partner, stationId, ChangeSubject.COUNTERPARTY, counterpartyId, null, label, "paymentCode");
        } else if (memberId != null) {
            recordRead(partner, stationId, ChangeSubject.MEMBER_BANK, memberId, memberId, label, "paymentCode");
        }
    }

    /**
     * Refuses an entry that is not the caller's to read before showing whether it holds an IBAN, so a refusal never
     * gives away whose bank details are stored, and records the read last.
     */
    private void requireCounterparty(
            StationSession session, Counterparty counterparty, String what, boolean needsIban) {
        var reader = readerOf(session);
        if (!reader.whole() && !reader.payees().counterpartyIds().contains(counterparty.id())) {
            throw FinanceRefusal.COUNTERPARTY_NOT_HERE.raise();
        }
        if (needsIban && counterparty.iban() == null) throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
        if (reader.whole()) return;
        recordRead(session, ChangeSubject.COUNTERPARTY, counterparty.id(), null, counterparty.name(), what);
    }

    /**
     * Refuses a member who is not the caller's to read before showing whether they stored bank details, and records
     * the read last, only where there are details to read.
     */
    private void requireMember(
            StationSession session, int memberId, @Nullable String holder, String what, boolean needsDetails) {
        var reader = readerOf(session);
        if (!reader.whole() && !reader.payees().memberIds().contains(memberId)) {
            throw FinanceRefusal.MEMBER_NOT_HERE.raise();
        }
        if (needsDetails && holder == null) throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
        if (reader.whole()) return;
        if (holder != null) recordRead(session, ChangeSubject.MEMBER_BANK, memberId, memberId, holder, what);
    }

    private void recordRead(
            StationSession session,
            ChangeSubject subject,
            int subjectId,
            @Nullable Integer memberId,
            String label,
            String what) {
        recordRead(ChangeActor.of(session), session.stationId(), subject, subjectId, memberId, label, what);
    }

    private void recordRead(
            ChangeActor actor,
            int stationId,
            ChangeSubject subject,
            int subjectId,
            @Nullable Integer memberId,
            String label,
            String what) {
        if (stations.isReadOnlyForTransfer(stationId)) {
            throw StorageRefusal.STATION_READ_ONLY_FOR_TRANSFER.raise();
        }
        changes.record(
                actor,
                ChangeEntry.of(stationId, subject, subjectId, ChangeAction.VIEWED, label)
                        .about(memberId)
                        .fields(null, Map.<String, Object>of("read", what)));
    }

    /**
     * Whether the caller may open the bank details of a member or an address book entry one at a time: any for
     * whoever keeps the books of a whole account, a payee for whoever keeps the books of a fund, none for anybody
     * else. Asking records nothing.
     *
     * @param session the caller
     * @param party   the member or the address book entry
     * @return true when the single read would let them
     */
    public boolean mayRead(StationSession session, FinanceParty party) {
        return findReader(session)
                .map(reader -> reader.whole() || reader.pays(party))
                .orElse(false);
    }

    private Reader readerOf(StationSession session) {
        return findReader(session).orElseThrow(FinanceRefusal.KEEPS_NO_BOOKS::raise);
    }

    private Optional<Reader> findReader(StationSession session) {
        var readable = access.readable(session);
        if (readable.stream().anyMatch(account -> account.access().books())) {
            return Optional.of(new Reader(true, new Payees(Set.of(), Set.of())));
        }
        var funds = access.readableFunds(session, readable).stream()
                .filter(fund -> fund.access().books())
                .map(fund -> fund.fund().id())
                .collect(Collectors.toSet());
        if (funds.isEmpty()) return Optional.empty();
        return Optional.of(new Reader(false, book.payeesOf(session.stationId(), funds)));
    }

    private static Counterparty named(Counterparty counterparty, boolean payee) {
        return new Counterparty(
                counterparty.id(),
                counterparty.stationId(),
                counterparty.name(),
                payee ? "" : null,
                null,
                "",
                null,
                "",
                counterparty.archived(),
                counterparty.createdAt());
    }

    private static MemberBankDetails named(MemberBankDetails bank) {
        return new MemberBankDetails(bank.memberId(), bank.accountHolder(), "", null, bank.updatedAt());
    }

    /**
     * Whose bank details a caller reads.
     *
     * @param whole  whether they keep the books of a whole account, which reads all
     * @param payees the payees of the funds whose books they keep otherwise
     */
    private record Reader(boolean whole, Payees payees) {

        /** Whether a member or an address book entry is a payee of their funds. */
        boolean pays(FinanceParty party) {
            Integer memberId = party.memberId();
            Integer counterpartyId = party.counterpartyId();
            if (memberId != null) return payees.memberIds().contains(memberId);
            return counterpartyId != null && payees.counterpartyIds().contains(counterpartyId);
        }
    }
}
