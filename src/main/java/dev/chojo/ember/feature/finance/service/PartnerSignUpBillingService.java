/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.events.entity.EventFederationRegistration;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentRecipient;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.finance.entity.PartnerBilling;
import dev.chojo.ember.feature.finance.entity.PartnerSignUp;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpPayment;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpState;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerBillingRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerBillingRepository.Billed;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceInvoiceIssue;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Bills the sign-ups of partner stations' members to an appointment date with a fee: one collective invoice to the
 * partner station over its members' accepted sign-ups, which the partner station settles with its families itself.
 * The partner station is the invoice's counterparty, taken into the address book under its name on first use. Every
 * position names the participant as the partner station last sent the name, or the partner station where it sent
 * none. No data of the partner's members crosses the federation for it.
 *
 * <p>Whoever keeps the books of the fee's fund bills; whoever handles the appointment's registrations sees where each
 * sign-up stands, without amounts. A sign-up signed off after billing stays on its invoice and shows as such, for the
 * bookkeeper to settle by hand; one on a cancelled invoice can be billed again. Billing locks the fee's account, so two
 * bookkeepers billing at once never put one sign-up on two invoices.
 */
@Singleton
public class PartnerSignUpBillingService {
    private final FinanceDuesRepository plans;
    private final FinanceBookingRepository bookings;
    private final FinancePartnerBillingRepository billings;
    private final EventRepository events;
    private final EventFederationRepository federation;
    private final FederationRepository partners;
    private final FinanceAccessService access;
    private final Provider<FinanceDocumentService> documents;
    private final FinanceAddressBookRepository book;
    private final FinanceAddressBookService addressBook;
    private final StationRepository stations;

    @Inject
    public PartnerSignUpBillingService(
            FinanceDuesRepository plans,
            FinanceBookingRepository bookings,
            FinancePartnerBillingRepository billings,
            EventRepository events,
            EventFederationRepository federation,
            FederationRepository partners,
            FinanceAccessService access,
            Provider<FinanceDocumentService> documents,
            FinanceAddressBookRepository book,
            FinanceAddressBookService addressBook,
            StationRepository stations) {
        this.plans = plans;
        this.bookings = bookings;
        this.billings = billings;
        this.events = events;
        this.federation = federation;
        this.partners = partners;
        this.access = access;
        this.documents = documents;
        this.book = book;
        this.addressBook = addressBook;
        this.stations = stations;
    }

    /**
     * How a collective invoice is issued.
     *
     * @param planId    the fee the sign-ups are billed for
     * @param partnerId the partner station billed
     * @param positions one position per sign-up billed
     * @param address   the partner station's postal address to print, the address book's where left out
     * @param email     where the invoice is mailed, the address book's where left out
     * @param dueDate   the day it is due, or null
     */
    public record CollectiveInvoiceRequest(
            int planId,
            int partnerId,
            @Nullable List<CollectivePosition> positions,
            @Nullable String address,
            @Nullable String email,
            @Nullable LocalDate dueDate) {}

    /**
     * One position of a collective invoice.
     *
     * @param registrationId the sign-up billed
     * @param text           what the position reads, the fee and the participant where left out
     * @param amountCents    what it charges, net of VAT
     * @param vatRate        the VAT rate in percent, 0 for a holder not liable to VAT
     */
    public record CollectivePosition(
            int registrationId, @Nullable String text, long amountCents, int vatRate) {}

    /**
     * The partner sign-ups under every fee of one appointment date of the caller's station, per fee and partner
     * station. Whoever handles the appointment's registrations or keeps the books of a fee's fund reads them;
     * anybody else gets none.
     *
     * @param session the caller
     * @param eventId the appointment
     * @param date    its date
     * @return the sign-ups per fee and partner station
     */
    public List<PartnerBilling> billingsOf(StationSession session, int eventId, LocalDate date) {
        requireOwnedEvent(session.stationId(), eventId);
        var reach = access.reachOf(session);
        boolean organiser = session.hasPermission(StationPermission.EVENT_REGISTRATION);
        var billable = billable(eventId, date).stream()
                .filter(plan -> organiser || booksOn(reach, plan))
                .toList();
        if (billable.isEmpty()) return List.of();
        var all = federation.findRegistrations(eventId, date);
        var registrations = byId(all);
        var accepted = all.stream()
                .filter(registration -> registration.status() == RegistrationStatus.ACCEPTED)
                .toList();
        var billed = billings.findByEventDate(eventId, date);
        var partnerById = new HashMap<Integer, FederationPartner>();
        boolean english = english(session.stationId());
        var names = new HashMap<Integer, String>();
        for (var registration : accepted) {
            var partner = partnerById.computeIfAbsent(
                    registration.partnerId(), id -> partners.findPartnerById(id).orElse(null));
            names.put(registration.id(), nameOf(registration, partner, english));
        }
        var result = new ArrayList<PartnerBilling>();
        for (var plan : billable) {
            boolean books = booksOn(reach, plan);
            var byPartner = new LinkedHashMap<Integer, List<PartnerSignUp>>();
            var onPlan = activeOn(plan, billed);
            for (var row : onPlan) {
                var registration = row.registrationId() == null ? null : registrations.get(row.registrationId());
                boolean standing = registration != null && registration.status() == RegistrationStatus.ACCEPTED;
                byPartner
                        .computeIfAbsent(Objects.requireNonNullElse(row.partnerId(), 0), key -> new ArrayList<>())
                        .add(new PartnerSignUp(
                                row.registrationId(),
                                row.name(),
                                PartnerSignUpState.onInvoice(row.status(), row.paidCents(), standing),
                                books ? row.invoiceId() : null));
            }
            var billedIds = registrationIds(onPlan);
            for (var registration : accepted) {
                if (billedIds.contains(registration.id())) continue;
                byPartner
                        .computeIfAbsent(registration.partnerId(), key -> new ArrayList<>())
                        .add(new PartnerSignUp(
                                registration.id(), names.get(registration.id()), PartnerSignUpState.UNBILLED, null));
            }
            byPartner.forEach((partnerKey, signUps) -> {
                var partner = partnerKey == 0
                        ? null
                        : partnerById.computeIfAbsent(
                                partnerKey, id -> partners.findPartnerById(id).orElse(null));
                boolean unbilled = signUps.stream().anyMatch(signUp -> signUp.state() == PartnerSignUpState.UNBILLED);
                result.add(new PartnerBilling(
                        plan.id(),
                        plan.name(),
                        partnerKey == 0 ? null : partnerKey,
                        partnerName(partner),
                        books,
                        books && unbilled && partner != null,
                        List.copyOf(signUps)));
            });
        }
        return result;
    }

    /**
     * Where each accepted sign-up of a partner station's member to an appointment date stands over every fee of the
     * date that is billed here, for the organisers: the least settled state, without amounts.
     *
     * @param stationId the caller's station, whose appointment it has to be
     * @param eventId   the appointment
     * @param date      its date
     * @return the state per sign-up
     */
    public List<PartnerSignUpPayment> paymentsOf(int stationId, int eventId, LocalDate date) {
        requireOwnedEvent(stationId, eventId);
        var billable = billable(eventId, date);
        if (billable.isEmpty()) return List.of();
        var billed = billings.findByEventDate(eventId, date);
        var least = new TreeMap<Integer, PartnerSignUpState>();
        for (var registration : accepted(eventId, date)) {
            for (var plan : billable) {
                var state = activeOn(plan, billed).stream()
                        .filter(row -> Integer.valueOf(registration.id()).equals(row.registrationId()))
                        .map(row -> PartnerSignUpState.onInvoice(row.status(), row.paidCents(), true))
                        .findFirst()
                        .orElse(PartnerSignUpState.UNBILLED);
                least.merge(registration.id(), state, (left, right) -> left.compareTo(right) <= 0 ? left : right);
            }
        }
        return least.entrySet().stream()
                .map(entry -> new PartnerSignUpPayment(entry.getKey(), entry.getValue()))
                .toList();
    }

    /**
     * Issues a collective invoice to a partner station over accepted sign-ups of its members not billed yet, one
     * position each, on the fee's account and fund and in its category. The partner station is the counterparty,
     * taken into the address book under its name with the address and mail given where it is not there yet.
     *
     * @param session the caller, who keeps the books of the fee's fund
     * @param eventId the appointment
     * @param date    its date
     * @param request what the invoice bills
     * @return the issued invoice
     */
    public FinanceDocument bill(StationSession session, int eventId, LocalDate date, CollectiveInvoiceRequest request) {
        requireOwnedEvent(session.stationId(), eventId);
        var plan = billable(eventId, date).stream()
                .filter(found -> found.id() == request.planId())
                .findFirst()
                .orElseThrow(FinanceRefusal.DUES_PLAN_NOT_HERE::raise);
        int accountId = Objects.requireNonNull(plan.accountId());
        access.requireBookkeeperOfFund(session, accountId, plan.fundId());
        var partner = partners.findPartnerById(request.partnerId())
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.SHARE_PARTNER_NOT_HERE::raise);
        var positions = Objects.requireNonNullElse(request.positions(), List.<CollectivePosition>of());
        boolean english = english(session.stationId());
        return Transactions.call(() -> {
            bookings.lockAccount(accountId);
            var open = unbilledOf(plan, eventId, date, partner.id());
            var chosen = new HashSet<Integer>();
            for (var position : positions) {
                if (!open.containsKey(position.registrationId()) || !chosen.add(position.registrationId())) {
                    throw FinanceRefusal.COLLECTIVE_SIGNUP_NOT_OPEN.raise();
                }
            }
            if (chosen.isEmpty()) throw FinanceRefusal.COLLECTIVE_SIGNUP_NOT_OPEN.raise();
            var names = new HashMap<Integer, String>();
            var drafts = new ArrayList<InvoicePositionDraft>();
            for (var position : positions) {
                var registration = open.get(position.registrationId());
                String name = nameOf(registration, partner, english);
                names.put(registration.id(), name);
                String text = position.text() == null || position.text().isBlank()
                        ? plan.name() + ": " + name
                        : position.text().strip();
                drafts.add(new InvoicePositionDraft(
                        text, BigDecimal.ONE, null, position.amountCents(), position.vatRate()));
            }
            var counterparty = counterpartyOf(session, partner, request);
            var issued = documents
                    .get()
                    .issueInvoice(
                            session,
                            new FinanceInvoiceIssue(
                                    accountId,
                                    plan.categoryId(),
                                    new FinanceDocumentRecipient(
                                            null, counterparty.id(), null, request.address(), request.email()),
                                    drafts,
                                    plan.name(),
                                    null,
                                    request.dueDate(),
                                    plan.fundId()));
            int invoiceId = Objects.requireNonNull(issued.invoiceId());
            for (var position : positions) {
                var registration = open.get(position.registrationId());
                billings.add(
                        invoiceId,
                        plan.id(),
                        registration.id(),
                        partner.id(),
                        registration.remoteMemberId().toString(),
                        names.get(registration.id()));
            }
            return issued;
        });
    }

    /** The accepted sign-ups of one partner station under a fee that no collective invoice bills yet, by id. */
    private Map<Integer, EventFederationRegistration> unbilledOf(
            FinanceDuesPlan plan, int eventId, LocalDate date, int partnerId) {
        var billedIds = registrationIds(activeOn(plan, billings.findByEventDate(eventId, date)));
        return accepted(eventId, date).stream()
                .filter(registration -> registration.partnerId() == partnerId)
                .filter(registration -> !billedIds.contains(registration.id()))
                .collect(Collectors.toMap(EventFederationRegistration::id, Function.identity()));
    }

    /**
     * The partner station as the address book keeps it: the entry under its name, or a new one with the address and
     * mail given.
     */
    private Counterparty counterpartyOf(
            StationSession session, FederationPartner partner, CollectiveInvoiceRequest request) {
        String name = partnerName(partner);
        return book.findByStation(session.stationId()).stream()
                .filter(entry -> !entry.archived() && entry.name().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> addressBook.createNamed(
                        session, new CounterpartyDraft(name, null, null, request.address(), request.email(), null)));
    }

    /**
     * Refuses an appointment that is not the station's.
     *
     * @param stationId the caller's station
     * @param eventId   the appointment
     */
    public void requireOwnedEvent(int stationId, int eventId) {
        events.findById(eventId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.DUES_EVENT_NOT_HERE::raise);
    }

    /** The fees of an appointment date paid into an account here, which alone take a collective invoice. */
    private List<FinanceDuesPlan> billable(int eventId, LocalDate date) {
        return plans.findFollowing(eventId, date).stream()
                .filter(plan -> plan.accountId() != null)
                .toList();
    }

    private List<EventFederationRegistration> accepted(int eventId, LocalDate date) {
        return federation.findRegistrations(eventId, date).stream()
                .filter(registration -> registration.status() == RegistrationStatus.ACCEPTED)
                .toList();
    }

    /** The sign-ups a fee bills on invoices that are not cancelled. */
    private static List<Billed> activeOn(FinanceDuesPlan plan, List<Billed> billed) {
        return billed.stream()
                .filter(row -> Integer.valueOf(plan.id()).equals(row.planId()))
                .filter(row -> PartnerSignUpState.onInvoice(row.status(), row.paidCents(), true)
                        != PartnerSignUpState.UNBILLED)
                .toList();
    }

    private static Set<Integer> registrationIds(List<Billed> billed) {
        return billed.stream()
                .map(Billed::registrationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private static Map<Integer, EventFederationRegistration> byId(List<EventFederationRegistration> registrations) {
        return registrations.stream()
                .collect(Collectors.toMap(EventFederationRegistration::id, Function.identity(), (left, right) -> left));
    }

    private static boolean booksOn(FinanceReach reach, FinanceDuesPlan plan) {
        Integer accountId = plan.accountId();
        return accountId != null && reach.books(accountId, plan.fundId());
    }

    /** The participant's name as the partner station last sent it, or a placeholder naming the partner station. */
    private String nameOf(
            EventFederationRegistration registration, @Nullable FederationPartner partner, boolean english) {
        return federation
                .getCachedName(registration.partnerId(), registration.remoteMemberId())
                .filter(name -> !name.isBlank())
                .orElseGet(() -> (english ? "Participant of " : "Teilnehmer der ") + partnerName(partner));
    }

    private boolean english(int stationId) {
        return "en".equals(StationFormat.languageOf(stations.findById(stationId).orElse(null)));
    }

    private static String partnerName(@Nullable FederationPartner partner) {
        String name = partner == null ? null : partner.partnerStationName();
        return name == null || name.isBlank() ? "Partnerorganisation" : name;
    }
}
