/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceExpectedPayment;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceStatementLine;
import dev.chojo.ember.feature.finance.entity.FinanceStatementSuggestion;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.PaymentReference;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What the open lines of a statement most likely are.
 *
 * <p>In this order: an open invoice of the account the caller may pay over the line's amount, going the line's
 * way, whose number the purpose holds, whose payee the line names, or whose payee's IBAN the line carries. An
 * approved reimbursement is among them as its receipt, found by the member's name or IBAN, and the caller's own
 * is never offered, since another person pays it. Then open dues of the account over exactly what is left of
 * them, named by the member's IBAN or name, the purpose a member is asked to write or the plan's name. Else a
 * booking entered by hand on the line's day over its amount that no line stands for yet; else a new booking, with
 * the address book entry or the member whose IBAN the line carries, and the category of the latest booking on the
 * account with them going the same way. Every invoice, dues entry and booking is suggested for one line at most,
 * the earliest line first.
 */
@Singleton
public class StatementSuggestions {
    private static final int SHORTEST_HINT = 3;

    private final FinanceStatementRepository statements;
    private final FinanceAddressBookRepository book;
    private final PayeeNames payees;

    @Inject
    public StatementSuggestions(
            FinanceStatementRepository statements, FinanceAddressBookRepository book, PayeeNames payees) {
        this.statements = statements;
        this.book = book;
        this.payees = payees;
    }

    /**
     * Suggests what each open line is.
     *
     * @param stationId the station
     * @param accountId the account of the statement
     * @param lines     the lines of the statement
     * @param payable   the open invoices the caller may pay, approved reimbursements among them as their receipts
     * @param openDues  the open dues paid into the statement's account
     * @return the suggestion per open line id
     */
    public Map<Integer, FinanceStatementSuggestion> suggest(
            int stationId,
            int accountId,
            List<FinanceStatementLine> lines,
            List<FinanceInvoice> payable,
            List<FinanceDuesEntry> openDues) {
        return suggest(stationId, accountId, lines, payable, openDues, List.of());
    }

    /**
     * Suggests what each open line is, payments partner stations expect on the account included.
     *
     * @param stationId the station
     * @param accountId the account of the statement
     * @param lines     the lines of the statement
     * @param payable   the open invoices the caller may pay, approved reimbursements among them as their receipts
     * @param openDues  the open dues paid into the statement's account
     * @param expected  the open payments partner stations expect on the account
     * @return the suggestion per open line id
     */
    public Map<Integer, FinanceStatementSuggestion> suggest(
            int stationId,
            int accountId,
            List<FinanceStatementLine> lines,
            List<FinanceInvoice> payable,
            List<FinanceDuesEntry> openDues,
            List<FinanceExpectedPayment> expected) {
        var open = lines.stream().filter(FinanceStatementLine::open).toList();
        var suggested = new HashMap<Integer, FinanceStatementSuggestion>();
        if (open.isEmpty()) return suggested;
        var openInvoices = payable.stream()
                .filter(invoice -> Integer.valueOf(accountId).equals(invoice.accountId()))
                .sorted(Comparator.comparing(FinanceInvoice::dueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparingInt(FinanceInvoice::id))
                .toList();
        var parties = Parties.of(
                stationId,
                book,
                payees,
                openInvoices.stream()
                        .map(FinanceInvoice::memberId)
                        .filter(Objects::nonNull)
                        .toList());
        LocalDate first = open.stream()
                .map(FinanceStatementLine::bookedOn)
                .min(LocalDate::compareTo)
                .orElseThrow();
        LocalDate last = open.stream()
                .map(FinanceStatementLine::bookedOn)
                .max(LocalDate::compareTo)
                .orElseThrow();
        var entered = statements.untakenBookings(accountId, first, last);
        var takenInvoices = new HashSet<Integer>();
        var takenBookings = new HashSet<Integer>();
        var takenDues = new HashSet<Integer>();
        var assignedByReference = new HashMap<Integer, Long>();
        var assignedToExpected = new HashMap<Integer, Long>();
        var duesOnAccount = openDues.stream()
                .filter(entry -> Objects.equals(entry.accountId(), accountId))
                .toList();
        var categories = new HashMap<String, Optional<FinanceStatementRepository.LatestBooked>>();
        for (var line : open) {
            var referenced = duesByReference(line, duesOnAccount, takenDues, assignedByReference);
            if (referenced.isPresent()) {
                assignedByReference.merge(referenced.get().id(), line.amountCents(), Long::sum);
                suggested.put(line.id(), FinanceStatementSuggestion.duesByReference(referenced.get()));
                continue;
            }
            var partnerReferenced = expectedByReference(line, expected, assignedToExpected);
            if (partnerReferenced.isPresent()) {
                assignedToExpected.merge(partnerReferenced.get().id(), line.amountCents(), Long::sum);
                suggested.put(line.id(), FinanceStatementSuggestion.expectedByReference(partnerReferenced.get()));
                continue;
            }
            var invoice = openInvoices.stream()
                    .filter(candidate -> !takenInvoices.contains(candidate.id()))
                    .filter(candidate -> amountFits(candidate, line))
                    .filter(candidate -> hinted(candidate, line, parties))
                    .findFirst();
            if (invoice.isPresent()) {
                takenInvoices.add(invoice.get().id());
                suggested.put(line.id(), FinanceStatementSuggestion.pay(invoice.get()));
                continue;
            }
            var paidInParts = new HashSet<>(takenDues);
            paidInParts.addAll(assignedByReference.keySet());
            var entry = duesFor(line, duesOnAccount, paidInParts, parties);
            if (entry.isPresent()) {
                takenDues.add(entry.get().id());
                suggested.put(line.id(), FinanceStatementSuggestion.dues(entry.get()));
                continue;
            }
            var booking = entered.stream()
                    .filter(candidate -> !takenBookings.contains(candidate.id()))
                    .filter(candidate -> sameDayAndAmount(candidate, line))
                    .findFirst();
            if (booking.isPresent()) {
                takenBookings.add(booking.get().id());
                suggested.put(line.id(), FinanceStatementSuggestion.link(booking.get()));
                continue;
            }
            suggested.put(line.id(), newBooking(accountId, line, parties, categories));
        }
        return suggested;
    }

    /**
     * The open dues whose reference a line carries in its purpose, whatever its name or IBAN: over what is left of
     * them or less, as a part payment, so several lines of one statement may pay one entry in parts. A line over more
     * than is left after the lines before it is left for a person.
     */
    private static Optional<FinanceDuesEntry> duesByReference(
            FinanceStatementLine line,
            List<FinanceDuesEntry> entries,
            Set<Integer> taken,
            Map<Integer, Long> assigned) {
        if (line.amountCents() <= 0) return Optional.empty();
        var references = PaymentReference.foundIn(line.purpose());
        if (references.isEmpty()) return Optional.empty();
        return entries.stream()
                .filter(entry -> !taken.contains(entry.id()))
                .filter(entry -> references.contains(entry.reference()))
                .filter(entry -> line.amountCents() <= entry.leftCents() - assigned.getOrDefault(entry.id(), 0L))
                .findFirst();
    }

    /**
     * The payment a partner station expects whose reference a line carries, over what is left of it or less, as
     * for own dues. A line over more is left for a person.
     */
    private static Optional<FinanceExpectedPayment> expectedByReference(
            FinanceStatementLine line, List<FinanceExpectedPayment> expected, Map<Integer, Long> assigned) {
        if (line.amountCents() <= 0 || expected.isEmpty()) return Optional.empty();
        var references = PaymentReference.foundIn(line.purpose());
        if (references.isEmpty()) return Optional.empty();
        return expected.stream()
                .filter(FinanceExpectedPayment::open)
                .filter(payment -> references.contains(payment.reference()))
                .filter(payment ->
                        line.amountCents() <= payment.missingCents() - assigned.getOrDefault(payment.id(), 0L))
                .findFirst();
    }

    /**
     * The open dues a line most likely pays: over exactly what is left of them, named by the member's IBAN, the
     * member's name or the purpose a member is asked to write, else by the plan's name alone.
     */
    private static Optional<FinanceDuesEntry> duesFor(
            FinanceStatementLine line, List<FinanceDuesEntry> entries, Set<Integer> taken, Parties parties) {
        if (line.amountCents() <= 0) return Optional.empty();
        var fitting = entries.stream()
                .filter(entry -> !taken.contains(entry.id()))
                .filter(entry -> entry.leftCents() == line.amountCents())
                .toList();
        String text = plain(line.counterpartyName()) + " " + plain(line.purpose());
        var byMember = fitting.stream()
                .filter(entry -> namesMember(entry, line, text, parties))
                .findFirst();
        if (byMember.isPresent()) return byMember;
        return fitting.stream()
                .filter(entry -> contains(text, entry.planName()))
                .findFirst();
    }

    private static boolean namesMember(
            FinanceDuesEntry entry, FinanceStatementLine line, String text, Parties parties) {
        Integer memberId = entry.memberId();
        String iban = line.counterpartyIban();
        if (memberId != null
                && iban != null
                && iban.equals(parties.ibanOfMember().get(memberId))) return true;
        return contains(text, entry.memberName()) || contains(text, FinanceDuesService.purposeOf(entry));
    }

    private static boolean contains(String text, String hint) {
        String plainHint = plain(hint);
        return plainHint.length() >= SHORTEST_HINT && text.contains(plainHint);
    }

    private FinanceStatementSuggestion newBooking(
            int accountId,
            FinanceStatementLine line,
            Parties parties,
            Map<String, Optional<FinanceStatementRepository.LatestBooked>> categories) {
        String iban = line.counterpartyIban();
        Integer counterpartyId =
                iban == null ? null : parties.counterpartyByIban().get(iban);
        Integer memberId = iban == null || counterpartyId != null
                ? null
                : parties.memberByIban().get(iban);
        boolean income = line.amountCents() > 0;
        String key = counterpartyId + "/" + memberId + "/" + income;
        var latest = categories.computeIfAbsent(
                key, ignored -> statements.latestBooked(accountId, counterpartyId, memberId, income));
        String name = parties.nameOf(counterpartyId, memberId, line.counterpartyName());
        return FinanceStatementSuggestion.book(
                latest.map(FinanceStatementRepository.LatestBooked::categoryId).orElse(null),
                counterpartyId,
                memberId,
                name,
                latest.map(FinanceStatementRepository.LatestBooked::fundId).orElse(null));
    }

    private static boolean amountFits(FinanceInvoice invoice, FinanceStatementLine line) {
        Long amount = invoice.amountCents();
        if (amount == null) return false;
        long expected = invoice.direction() == InvoiceDirection.INCOMING ? -amount : amount;
        return expected == line.amountCents();
    }

    private static boolean hinted(FinanceInvoice invoice, FinanceStatementLine line, Parties parties) {
        String payeeName = parties.nameOf(invoice.counterpartyId(), invoice.memberId(), invoice.counterpartyName());
        String purpose = plain(line.purpose());
        String lineName = plain(line.counterpartyName());
        String number = plain(invoice.invoiceNumber());
        if (number.length() >= SHORTEST_HINT && purpose.contains(number)) return true;
        String payee = plain(payeeName);
        if (payee.length() >= SHORTEST_HINT && (lineName + " " + purpose).contains(payee)) return true;
        if (lineName.length() >= SHORTEST_HINT && payee.contains(lineName)) return true;
        String iban = line.counterpartyIban();
        return iban != null && iban.equals(parties.ibanOf(invoice));
    }

    private static boolean sameDayAndAmount(FinanceBooking booking, FinanceStatementLine line) {
        return booking.bookedOn().equals(line.bookedOn()) && booking.amountCents() == line.amountCents();
    }

    private static String plain(@Nullable String text) {
        return Objects.requireNonNullElse(text, "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /**
     * What a station knows of who pays and is paid, read once per statement: the IBANs and names of its address
     * book entries, and the IBANs and official names of its members with bank details or named by an invoice.
     */
    private record Parties(
            Map<String, Integer> counterpartyByIban,
            Map<String, Integer> memberByIban,
            Map<Integer, String> ibanOfCounterparty,
            Map<Integer, String> ibanOfMember,
            Map<Integer, String> counterpartyNames,
            Map<Integer, String> memberNames) {

        static Parties of(
                int stationId, FinanceAddressBookRepository book, PayeeNames payees, List<Integer> invoiceMembers) {
            var counterpartyByIban = new HashMap<String, Integer>();
            var ibanOfCounterparty = new HashMap<Integer, String>();
            var counterpartyNames = new HashMap<Integer, String>();
            for (var counterparty : book.findByStation(stationId)) {
                counterpartyNames.put(counterparty.id(), counterparty.name());
                String iban = counterparty.iban();
                if (iban == null || counterparty.archived()) continue;
                counterpartyByIban.putIfAbsent(iban, counterparty.id());
                ibanOfCounterparty.put(counterparty.id(), iban);
            }
            var memberByIban = new HashMap<String, Integer>();
            var ibanOfMember = new HashMap<Integer, String>();
            for (var bank : book.banksAt(stationId)) {
                memberByIban.putIfAbsent(bank.iban(), bank.memberId());
                ibanOfMember.put(bank.memberId(), bank.iban());
            }
            var named = new HashSet<>(invoiceMembers);
            named.addAll(ibanOfMember.keySet());
            return new Parties(
                    counterpartyByIban,
                    memberByIban,
                    ibanOfCounterparty,
                    ibanOfMember,
                    counterpartyNames,
                    payees.officialNames(named));
        }

        String nameOf(@Nullable Integer counterpartyId, @Nullable Integer memberId, String typed) {
            if (counterpartyId != null) return counterpartyNames.getOrDefault(counterpartyId, typed);
            if (memberId != null) return memberNames.getOrDefault(memberId, typed);
            return typed;
        }

        @Nullable
        String ibanOf(FinanceInvoice invoice) {
            Integer counterpartyId = invoice.counterpartyId();
            if (counterpartyId != null) return ibanOfCounterparty.get(counterpartyId);
            Integer memberId = invoice.memberId();
            return memberId == null ? null : ibanOfMember.get(memberId);
        }
    }
}
