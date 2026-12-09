/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.ClaimDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceExpectedPayment;
import dev.chojo.ember.feature.finance.entity.FinanceStatementLine;
import dev.chojo.ember.feature.finance.entity.FinanceStatementSuggestion;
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
 * <p>In this order: an open claim of the account whose reference the line carries, going the line's way, over what
 * is left of it or less, which books the line on import; then what a partner station expects by its reference. Then
 * an open claim over exactly what is left of it, going the line's way, named by its number, its party's name or
 * IBAN, or the purpose a member is asked to write; then one named by the plan's name alone. Else a booking entered
 * by hand on the line's day over its amount that no line stands for yet; else a new booking, with the address book
 * entry or the member whose IBAN the line carries, and the category of the latest booking on the account with them
 * going the same way. Every claim and booking is suggested for one line at most, the earliest line first, except
 * that several lines carrying one reference may pay one claim in parts. Which claims are offered is up to the
 * caller, who leaves out what the reader may not pay, such as their own reimbursement.
 */
@Singleton
public class StatementSuggestions {
    private static final int SHORTEST_HINT = 3;

    private final FinanceStatementRepository statements;
    private final FinanceAddressBookRepository book;
    private final PayeeNames payees;

    /**
     * Creates the suggestions.
     *
     * @param statements the statements, for bookings entered by hand and earlier categories
     * @param book       the address book, for names and IBANs
     * @param payees     the official names of members
     */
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
     * @param claims    the open claims of the account the caller may pay
     * @param expected  the open payments partner stations expect on the account
     * @param inParts   whether several lines carrying one reference may pay its claim in parts, as on import where
     *                  each line is booked on its own; a review confirming lines together offers a claim once
     * @return the suggestion per open line id
     */
    public Map<Integer, FinanceStatementSuggestion> suggest(
            int stationId,
            int accountId,
            List<FinanceStatementLine> lines,
            List<FinanceClaim> claims,
            List<FinanceExpectedPayment> expected,
            boolean inParts) {
        var open = lines.stream().filter(FinanceStatementLine::open).toList();
        var suggested = new HashMap<Integer, FinanceStatementSuggestion>();
        if (open.isEmpty()) return suggested;
        var onAccount = claims.stream()
                .filter(claim -> Objects.equals(claim.accountId(), accountId))
                .sorted(Comparator.comparing(FinanceClaim::dueOn, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparingInt(FinanceClaim::id))
                .toList();
        var parties = Parties.of(
                stationId,
                book,
                payees,
                onAccount.stream()
                        .map(FinanceClaim::memberId)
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
        var takenClaims = new HashSet<Integer>();
        var takenBookings = new HashSet<Integer>();
        var assignedByReference = new HashMap<Integer, Long>();
        var assignedToExpected = new HashMap<Integer, Long>();
        var categories = new HashMap<String, Optional<FinanceStatementRepository.LatestBooked>>();
        for (var line : open) {
            var referenced = byReference(line, onAccount, takenClaims, assignedByReference);
            if (referenced.isPresent()) {
                assignedByReference.merge(referenced.get().id(), Math.abs(line.amountCents()), Long::sum);
                if (!inParts) takenClaims.add(referenced.get().id());
                suggested.put(
                        line.id(),
                        FinanceStatementSuggestion.settle(
                                referenced.get(), referenced.get().label(), true));
                continue;
            }
            var partnerReferenced = expectedByReference(line, expected, assignedToExpected);
            if (partnerReferenced.isPresent()) {
                assignedToExpected.merge(partnerReferenced.get().id(), line.amountCents(), Long::sum);
                suggested.put(line.id(), FinanceStatementSuggestion.expectedByReference(partnerReferenced.get()));
                continue;
            }
            var blocked = new HashSet<>(takenClaims);
            blocked.addAll(assignedByReference.keySet());
            var fitting = onAccount.stream()
                    .filter(candidate -> !blocked.contains(candidate.id()))
                    .filter(candidate -> signedOpen(candidate) == line.amountCents())
                    .toList();
            String text = plain(line.counterpartyName()) + " " + plain(line.purpose());
            var claim = fitting.stream()
                    .filter(candidate -> named(candidate, line, text, parties))
                    .findFirst()
                    .or(() -> fitting.stream()
                            .filter(candidate -> candidate.duesEntryId() != null)
                            .filter(candidate -> contains(text, candidate.label()))
                            .findFirst());
            if (claim.isPresent()) {
                takenClaims.add(claim.get().id());
                suggested.put(
                        line.id(),
                        FinanceStatementSuggestion.settle(
                                claim.get(), claim.get().label(), false));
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
     * The open claim whose reference a line carries in its purpose, whatever its name or IBAN, going the line's way
     * and over what is left of it or less, as a part payment, so several lines of one statement may pay one claim in
     * parts. A line over more than is left after the lines before it is left for a person.
     */
    private static Optional<FinanceClaim> byReference(
            FinanceStatementLine line, List<FinanceClaim> claims, Set<Integer> taken, Map<Integer, Long> assigned) {
        if (line.amountCents() == 0) return Optional.empty();
        var references = PaymentReference.foundIn(line.purpose());
        if (references.isEmpty()) return Optional.empty();
        return claims.stream()
                .filter(claim -> !taken.contains(claim.id()))
                .filter(claim -> claim.reference() != null && references.contains(claim.reference()))
                .filter(claim -> Long.signum(signedOpen(claim)) == Long.signum(line.amountCents()))
                .filter(claim ->
                        Math.abs(line.amountCents()) <= claim.openCents() - assigned.getOrDefault(claim.id(), 0L))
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

    private static long signedOpen(FinanceClaim claim) {
        return claim.direction() == ClaimDirection.PAYABLE ? -claim.openCents() : claim.openCents();
    }

    /**
     * Whether a line names a claim: by an invoice's number in its purpose, by the party's name or IBAN, or by the
     * purpose a member is asked to write for dues.
     */
    private static boolean named(FinanceClaim claim, FinanceStatementLine line, String text, Parties parties) {
        String iban = line.counterpartyIban();
        if (iban != null && iban.equals(parties.ibanOf(claim))) return true;
        String party = plain(parties.nameOf(claim.counterpartyId(), claim.memberId(), claim.partyName()));
        String lineName = plain(line.counterpartyName());
        if (party.length() >= SHORTEST_HINT && text.contains(party)) return true;
        if (lineName.length() >= SHORTEST_HINT && party.contains(lineName)) return true;
        if (claim.invoiceId() != null) return contains(plain(line.purpose()), claim.label());
        return contains(text, claim.purpose());
    }

    private static boolean contains(String text, @Nullable String hint) {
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

    private static boolean sameDayAndAmount(FinanceBooking booking, FinanceStatementLine line) {
        return booking.bookedOn().equals(line.bookedOn()) && booking.amountCents() == line.amountCents();
    }

    private static String plain(@Nullable String text) {
        return Objects.requireNonNullElse(text, "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /**
     * What a station knows of who pays and is paid, read once per statement: the IBANs and names of its address
     * book entries, and the IBANs and official names of its members with bank details or named by a claim.
     */
    private record Parties(
            Map<String, Integer> counterpartyByIban,
            Map<String, Integer> memberByIban,
            Map<Integer, String> ibanOfCounterparty,
            Map<Integer, String> ibanOfMember,
            Map<Integer, String> counterpartyNames,
            Map<Integer, String> memberNames) {

        static Parties of(
                int stationId, FinanceAddressBookRepository book, PayeeNames payees, List<Integer> claimMembers) {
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
            var named = new HashSet<>(claimMembers);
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
        String ibanOf(FinanceClaim claim) {
            Integer counterpartyId = claim.counterpartyId();
            if (counterpartyId != null) return ibanOfCounterparty.get(counterpartyId);
            Integer memberId = claim.memberId();
            return memberId == null ? null : ibanOfMember.get(memberId);
        }
    }
}
