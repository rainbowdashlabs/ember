/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.Bic;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The address book of a station's finances: the people and companies outside the station money goes to
 * or comes from, and the bank details members give for money paid to them.
 *
 * <p>Both are read by the people who keep the books of at least one account, because they are the ones
 * who pay. A member enters and removes their own bank details; the people who keep the books may do the same
 * for a member, which is what a member without a login of their own needs.
 *
 * <p>The checks on who asks and on which station an entry or a member belongs to run once, in
 * {@link FinanceAddressBookGuards}; the methods taking an entry or a member id take what those checks
 * returned.
 */
@Singleton
public class FinanceAddressBookService {
    private static final int NAME_LIMIT = 200;
    private static final long PAYMENT_LIMIT_CENTS = 99_999_999_999L;

    private final FinanceAddressBookRepository book;
    private final FinanceAccessService access;
    private final StationMemberRepository members;
    private final PaymentCodeService codes;

    @Inject
    public FinanceAddressBookService(
            FinanceAddressBookRepository book,
            FinanceAccessService access,
            StationMemberRepository members,
            PaymentCodeService codes) {
        this.book = book;
        this.access = access;
        this.members = members;
        this.codes = codes;
    }

    /**
     * The counterparties of the caller's station.
     *
     * @param session the caller, who keeps the books of at least one account
     * @return the counterparties, archived ones last
     */
    public List<Counterparty> counterparties(StationSession session) {
        access.requireKeepsBooks(session);
        return book.findByStation(session.stationId());
    }

    /**
     * A counterparty of the caller's station, asked for by somebody who keeps the books of an account there.
     *
     * @param session        the caller
     * @param counterpartyId the counterparty
     * @return the counterparty
     */
    public Counterparty requireCounterparty(StationSession session, int counterpartyId) {
        access.requireKeepsBooks(session);
        return book.findById(counterpartyId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
    }

    /**
     * Adds a counterparty.
     *
     * @param session the caller, who keeps the books of at least one account
     * @param draft   the values entered
     * @return the stored counterparty
     */
    public Counterparty create(StationSession session, CounterpartyDraft draft) {
        access.requireKeepsBooks(session);
        return book.create(session.stationId(), checked(draft));
    }

    /**
     * Changes a counterparty.
     *
     * @param counterparty the counterparty, already checked by {@link FinanceAddressBookGuards}
     * @param draft        the values entered
     * @return the stored counterparty
     */
    public Counterparty update(Counterparty counterparty, CounterpartyDraft draft) {
        return book.update(counterparty.id(), checked(draft)).orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
    }

    /**
     * Archives a counterparty or offers it again.
     *
     * @param counterparty the counterparty, already checked by {@link FinanceAddressBookGuards}
     * @param archived     whether it is archived from now on
     * @return the counterparty
     */
    public Counterparty setArchived(Counterparty counterparty, boolean archived) {
        book.setArchived(counterparty.id(), archived);
        return book.findById(counterparty.id()).orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
    }

    /**
     * Removes a counterparty.
     *
     * @param counterparty the counterparty, already checked by {@link FinanceAddressBookGuards}
     */
    public void delete(Counterparty counterparty) {
        book.delete(counterparty.id(), counterparty.stationId());
    }

    /**
     * The payment code for a transfer to a counterparty.
     *
     * @param counterparty the counterparty, already checked by {@link FinanceAddressBookGuards}
     * @param amountCents  the amount, null to let the payer type it
     * @param text         the purpose, or null
     * @return the PNG image
     */
    public byte[] counterpartyCode(Counterparty counterparty, @Nullable Long amountCents, @Nullable String text) {
        String iban = counterparty.iban();
        if (iban == null) throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
        return codes.png(new PaymentOrder(
                counterparty.name(), new Iban(iban), counterparty.bic(), checkedAmount(amountCents), text));
    }

    /**
     * The caller's own bank details.
     *
     * @param session the caller
     * @return their details, empty when they gave none
     */
    public Optional<MemberBankDetails> ownBank(StationSession session) {
        return book.bankOf(session.member().id());
    }

    /**
     * Stores the caller's own bank details.
     *
     * @param session       the caller
     * @param accountHolder the name the account is held in
     * @param typedIban     the IBAN as typed
     * @param bic           the BIC, or null
     * @return the stored details
     */
    public MemberBankDetails saveOwnBank(
            StationSession session, @Nullable String accountHolder, @Nullable String typedIban, @Nullable String bic) {
        return saveBank(session.member().id(), accountHolder, typedIban, bic);
    }

    /**
     * Removes the caller's own bank details.
     *
     * @param session the caller
     */
    public void deleteOwnBank(StationSession session) {
        book.deleteBank(session.member().id());
    }

    /**
     * A member of the caller's station, asked about by somebody who keeps the books of an account there.
     *
     * @param session  the caller
     * @param memberId the member
     * @return the member's id
     */
    public int requireMemberHere(StationSession session, int memberId) {
        access.requireKeepsBooks(session);
        return members.findById(memberId)
                .filter(member -> member.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.MEMBER_NOT_HERE::raise)
                .id();
    }

    /**
     * The bank details of the members of the caller's station.
     *
     * @param session the caller, who keeps the books of at least one account
     * @return one entry per member who has bank details
     */
    public List<MemberBankDetails> memberBanks(StationSession session) {
        access.requireKeepsBooks(session);
        return book.banksAt(session.stationId());
    }

    /**
     * The bank details a member gave, or that the people who keep the books entered for them.
     *
     * @param memberId the member, already checked by {@link FinanceAddressBookGuards}
     * @return the details, empty when there are none
     */
    public Optional<MemberBankDetails> bankOfMember(int memberId) {
        return book.bankOf(memberId);
    }

    /**
     * Stores a member's bank details for them.
     *
     * @param memberId      the member, already checked by {@link FinanceAddressBookGuards}
     * @param accountHolder the name the account is held in
     * @param typedIban     the IBAN as typed
     * @param bic           the BIC, or null
     * @return the stored details
     */
    public MemberBankDetails saveMemberBank(
            int memberId, @Nullable String accountHolder, @Nullable String typedIban, @Nullable String bic) {
        return saveBank(memberId, accountHolder, typedIban, bic);
    }

    /**
     * Removes a member's bank details for them.
     *
     * @param memberId the member, already checked by {@link FinanceAddressBookGuards}
     */
    public void deleteMemberBank(int memberId) {
        book.deleteBank(memberId);
    }

    /**
     * The payment code for a transfer to a member.
     *
     * @param memberId    the member, already checked by {@link FinanceAddressBookGuards}
     * @param amountCents the amount, null to let the payer type it
     * @param text        the purpose, or null
     * @return the PNG image
     */
    public byte[] memberCode(int memberId, @Nullable Long amountCents, @Nullable String text) {
        var bank = book.bankOf(memberId).orElseThrow(FinanceRefusal.PAYEE_WITHOUT_IBAN::raise);
        return codes.png(new PaymentOrder(
                bank.accountHolder(), new Iban(bank.iban()), bank.bic(), checkedAmount(amountCents), text));
    }

    private MemberBankDetails saveBank(
            int memberId, @Nullable String accountHolder, @Nullable String typedIban, @Nullable String bic) {
        String holder = checkedName(accountHolder, FinanceRefusal.BANK_HOLDER_MISSING);
        var iban =
                Iban.parse(Objects.requireNonNullElse(typedIban, "")).orElseThrow(FinanceRefusal.IBAN_NOT_VALID::raise);
        return book.saveBank(memberId, holder, iban.value(), Bic.checked(bic));
    }

    private static @Nullable Long checkedAmount(@Nullable Long amountCents) {
        if (amountCents == null) return null;
        if (amountCents <= 0) throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
        if (amountCents > PAYMENT_LIMIT_CENTS) throw FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH.raise();
        return amountCents;
    }

    private static CounterpartyDraft checked(CounterpartyDraft draft) {
        String name = checkedName(draft.name(), FinanceRefusal.COUNTERPARTY_NAME_MISSING);
        String typedIban = stripped(draft.iban());
        String iban = typedIban == null
                ? null
                : Iban.parse(typedIban)
                        .orElseThrow(FinanceRefusal.IBAN_NOT_VALID::raise)
                        .value();
        return new CounterpartyDraft(
                name,
                iban,
                Bic.checked(draft.bic()),
                stripped(draft.address()),
                stripped(draft.email()),
                stripped(draft.note()));
    }

    private static String checkedName(@Nullable String typed, FinanceRefusal missing) {
        String name = Objects.requireNonNullElse(typed, "").strip();
        if (name.isEmpty()) throw missing.raise();
        if (name.length() > NAME_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        return name;
    }

    private static @Nullable String stripped(@Nullable String value) {
        if (value == null) return null;
        String result = value.strip();
        return result.isEmpty() ? null : result;
    }
}
