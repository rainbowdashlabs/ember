/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.MemberBankChanged;
import dev.chojo.ember.feature.finance.entity.Bic;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The address book of a station's finances: the people and companies outside the station money goes to
 * or comes from, and the bank details members give for money paid to them.
 *
 * <p>{@link FinanceBankReads} decides who reads them. A member enters and removes their own bank details; whoever keeps the
 * books of a whole account changes the address book and may enter and remove a member's bank details for them, which
 * is what a member without a login of their own needs. The member's household and the other bookkeepers of whole
 * accounts are notified of such a change.
 *
 * <p>The checks on who asks and on which station an entry or a member belongs to run once, in
 * {@link FinanceAddressBookGuards}; the methods taking an entry or a member id take what those checks
 * returned.
 */
@Singleton
public class FinanceAddressBookService {
    private static final int NAME_LIMIT = 200;

    private final FinanceAddressBookRepository book;
    private final FinanceAccessService access;
    private final PaymentCodeService codes;
    private final FinanceChangeLog changes;
    private final DomainEventBus events;

    @Inject
    public FinanceAddressBookService(
            FinanceAddressBookRepository book,
            FinanceAccessService access,
            PaymentCodeService codes,
            FinanceChangeLog changes,
            DomainEventBus events) {
        this.book = book;
        this.access = access;
        this.codes = codes;
        this.changes = changes;
        this.events = events;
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
        return createNamed(session, draft);
    }

    /**
     * Adds a counterparty a bookkeeper names on a record of their fund, such as the partner station a collective
     * invoice goes to. Naming a party is open to the bookkeepers of a fund too, and is logged like any other entry.
     *
     * @param session the caller, already checked to keep the books the record goes to
     * @param draft   the values entered
     * @return the stored counterparty
     */
    public Counterparty createNamed(StationSession session, CounterpartyDraft draft) {
        return Transactions.call(() -> {
            var created = book.create(session.stationId(), checked(draft));
            changes.record(
                    ChangeActor.of(session),
                    counterpartyEntry(created, ChangeAction.CREATED).fields(null, counterpartyFields(created)));
            return created;
        });
    }

    /**
     * Changes a counterparty.
     *
     * @param counterparty the counterparty, already checked by {@link FinanceAddressBookGuards}
     * @param draft        the values entered
     * @param actor        who changes it
     * @return the stored counterparty
     */
    public Counterparty update(Counterparty counterparty, CounterpartyDraft draft, ChangeActor actor) {
        return Transactions.call(() -> {
            var changed = book.update(counterparty.id(), checked(draft))
                    .orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
            changes.change(
                    actor,
                    counterpartyEntry(changed, ChangeAction.CHANGED),
                    counterpartyFields(counterparty),
                    counterpartyFields(changed));
            return changed;
        });
    }

    /**
     * Archives a counterparty or offers it again.
     *
     * @param counterparty the counterparty, already checked by {@link FinanceAddressBookGuards}
     * @param archived     whether it is archived from now on
     * @param actor        who archives it
     * @return the counterparty
     */
    public Counterparty setArchived(Counterparty counterparty, boolean archived, ChangeActor actor) {
        return Transactions.call(() -> {
            book.setArchived(counterparty.id(), archived);
            changes.change(
                    actor,
                    counterpartyEntry(counterparty, ChangeAction.CHANGED),
                    Map.of("archived", counterparty.archived()),
                    Map.of("archived", archived));
            return book.findById(counterparty.id()).orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
        });
    }

    /**
     * Removes a counterparty.
     *
     * @param counterparty the counterparty, already checked by {@link FinanceAddressBookGuards}
     * @param actor        who removes it
     */
    public void delete(Counterparty counterparty, ChangeActor actor) {
        Transactions.run(() -> {
            book.delete(counterparty.id(), counterparty.stationId());
            changes.record(
                    actor,
                    counterpartyEntry(counterparty, ChangeAction.DELETED)
                            .fields(counterpartyFields(counterparty), null));
        });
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
                counterparty.name(),
                new Iban(iban),
                counterparty.bic(),
                PaymentCodeService.checkedAmount(amountCents),
                text));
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
        return saveBank(
                ChangeActor.of(session), session.stationId(), session.member().id(), accountHolder, typedIban, bic);
    }

    /**
     * Removes the caller's own bank details.
     *
     * @param session the caller
     */
    public void deleteOwnBank(StationSession session) {
        deleteBank(
                ChangeActor.of(session), session.stationId(), session.member().id());
    }

    /**
     * Stores a member's bank details for them, and notifies the member's household and the other bookkeepers of whole
     * accounts.
     *
     * @param session       the caller, who keeps the books of a whole account
     * @param memberId      the member, already checked by {@link FinanceAddressBookGuards}
     * @param accountHolder the name the account is held in
     * @param typedIban     the IBAN as typed
     * @param bic           the BIC, or null
     * @return the stored details
     */
    public MemberBankDetails saveMemberBank(
            StationSession session,
            int memberId,
            @Nullable String accountHolder,
            @Nullable String typedIban,
            @Nullable String bic) {
        var saved = saveBank(ChangeActor.of(session), session.stationId(), memberId, accountHolder, typedIban, bic);
        noticeBankChange(session, memberId, saved.iban());
        return saved;
    }

    /**
     * Removes a member's bank details for them, and notifies the member's household and the other bookkeepers of whole
     * accounts.
     *
     * @param session  the caller, who keeps the books of a whole account
     * @param memberId the member, already checked by {@link FinanceAddressBookGuards}
     */
    public void deleteMemberBank(StationSession session, int memberId) {
        if (deleteBank(ChangeActor.of(session), session.stationId(), memberId)) {
            noticeBankChange(session, memberId, null);
        }
    }

    /**
     * Removes a member's bank details without a notice, logged for whoever removes them.
     *
     * @param actor     who removes them, such as the system for a former member with nothing open
     * @param stationId the member's station
     * @param memberId  the member
     * @return whether there were details to remove
     */
    public boolean removeBank(ChangeActor actor, int stationId, int memberId) {
        return deleteBank(actor, stationId, memberId);
    }

    private void noticeBankChange(StationSession session, int memberId, @Nullable String iban) {
        if (session.member().id() == memberId) return;
        var actor = ChangeActor.of(session);
        events.publish(new MemberBankChanged(
                session.stationId(),
                memberId,
                session.member().id(),
                actor instanceof ChangeActor.Member member ? member.name() : "",
                FinanceChangeLog.masked(iban)));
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
                bank.accountHolder(),
                new Iban(bank.iban()),
                bank.bic(),
                PaymentCodeService.checkedAmount(amountCents),
                text));
    }

    private MemberBankDetails saveBank(
            ChangeActor actor,
            int stationId,
            int memberId,
            @Nullable String accountHolder,
            @Nullable String typedIban,
            @Nullable String bic) {
        String holder = checkedName(accountHolder, FinanceRefusal.BANK_HOLDER_MISSING);
        var iban =
                Iban.parse(Objects.requireNonNullElse(typedIban, "")).orElseThrow(FinanceRefusal.IBAN_NOT_VALID::raise);
        return Transactions.call(() -> {
            var before = book.bankOf(memberId).orElse(null);
            var saved = book.saveBank(memberId, holder, iban.value(), Bic.checked(bic));
            var action = before == null ? ChangeAction.CREATED : ChangeAction.CHANGED;
            changes.change(
                    actor,
                    bankEntry(stationId, memberId, saved.accountHolder(), action),
                    before == null ? null : bankFields(before),
                    bankFields(saved));
            return saved;
        });
    }

    private boolean deleteBank(ChangeActor actor, int stationId, int memberId) {
        return Transactions.call(() -> {
            var before = book.bankOf(memberId).orElse(null);
            book.deleteBank(memberId);
            if (before == null) return false;
            changes.record(
                    actor,
                    bankEntry(stationId, memberId, before.accountHolder(), ChangeAction.DELETED)
                            .fields(bankFields(before), null));
            return true;
        });
    }

    private static ChangeEntry counterpartyEntry(Counterparty counterparty, ChangeAction action) {
        return ChangeEntry.of(
                counterparty.stationId(), ChangeSubject.COUNTERPARTY, counterparty.id(), action, counterparty.name());
    }

    private static Map<String, Object> counterpartyFields(Counterparty counterparty) {
        var fields = new LinkedHashMap<String, Object>();
        fields.put("name", counterparty.name());
        fields.put("iban", FinanceChangeLog.masked(counterparty.iban()));
        fields.put("bic", counterparty.bic());
        fields.put("address", counterparty.address());
        fields.put("email", counterparty.email());
        return fields;
    }

    private static ChangeEntry bankEntry(int stationId, int memberId, String accountHolder, ChangeAction action) {
        return ChangeEntry.of(stationId, ChangeSubject.MEMBER_BANK, memberId, action, accountHolder)
                .about(memberId);
    }

    private static Map<String, Object> bankFields(MemberBankDetails bank) {
        var fields = new LinkedHashMap<String, Object>();
        fields.put("accountHolder", bank.accountHolder());
        fields.put("iban", FinanceChangeLog.masked(bank.iban()));
        fields.put("bic", bank.bic());
        return fields;
    }

    private static CounterpartyDraft checked(CounterpartyDraft draft) {
        String name = checkedName(draft.name(), FinanceRefusal.COUNTERPARTY_NAME_MISSING);
        String typedIban = Texts.strippedOrNull(draft.iban());
        String iban = typedIban == null
                ? null
                : Iban.parse(typedIban)
                        .orElseThrow(FinanceRefusal.IBAN_NOT_VALID::raise)
                        .value();
        return new CounterpartyDraft(
                name,
                iban,
                Bic.checked(draft.bic()),
                Texts.strippedOrNull(draft.address()),
                Texts.strippedOrNull(draft.email()),
                Texts.strippedOrNull(draft.note()));
    }

    private static String checkedName(@Nullable String typed, FinanceRefusal missing) {
        String name = Texts.strip(typed);
        if (name.isEmpty()) throw missing.raise();
        if (name.length() > NAME_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        return name;
    }
}
