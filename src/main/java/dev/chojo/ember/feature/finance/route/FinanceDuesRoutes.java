/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDues;
import dev.chojo.ember.feature.finance.entity.PartnerBilling;
import dev.chojo.ember.feature.finance.entity.SignUpPayments;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.feature.finance.service.FinanceDuesGuards;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.finance.service.PartnerSignUpBillingService;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.feature.finance.route.PaymentCodeQuery.amountOf;

/**
 * Membership dues: plans of what the members owe for a year, the dues of each member, and the payments on them.
 * Open to every signed-in member at the route; {@link FinanceDuesGuards} and the service decide who reads and
 * keeps which plan. A member reads their own dues and the payment code for them. How far the sign-ups of an
 * appointment paid is read by whoever handles its sign-ups: those who handle every sign-up and the managers of its
 * category, nobody else.
 */
@Singleton
public class FinanceDuesRoutes implements Routes {
    private static final String PNG = "image/png";

    private final FinanceDuesService dues;
    private final FinanceDuesGuards guards;
    private final EventDuesService eventDues;
    private final PartnerSignUpBillingService partnerBilling;
    private final EventVisibility visibility;
    private final EventAuthority authority;
    private final EventGroupService groups;

    @Inject
    public FinanceDuesRoutes(
            FinanceDuesService dues,
            FinanceDuesGuards guards,
            EventDuesService eventDues,
            PartnerSignUpBillingService partnerBilling,
            EventVisibility visibility,
            EventAuthority authority,
            EventGroupService groups) {
        this.groups = groups;
        this.dues = dues;
        this.guards = guards;
        this.eventDues = eventDues;
        this.partnerBilling = partnerBilling;
        this.visibility = visibility;
        this.authority = authority;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/finance/dues";
        routes.get(base + "/plans", this::plans, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/plans", this::create, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/plans/event", this::createForEvent, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/plans/event", this::plansForEvent, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/events/{id}/dates/{date}/payments",
                this::paymentsOfSignUps,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS,
                StationModule.FINANCE);
        routes.get(
                prefix + "/event-groups/{id}/payments",
                this::paymentsOfGroupSignUps,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS,
                StationModule.FINANCE);
        routes.get(
                prefix + "/events/{id}/dates/{date}/partner-billings",
                this::partnerBillings,
                StationPermission.LOGIN,
                StationModule.EVENTS,
                StationModule.FINANCE);
        routes.post(
                prefix + "/events/{id}/dates/{date}/collective-invoices",
                this::billPartner,
                StationPermission.LOGIN,
                StationModule.EVENTS,
                StationModule.FINANCE);
        routes.get(base + "/plans/{id}", this::plan, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(base + "/plans/{id}", this::update, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(base + "/plans/{id}", this::delete, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/plans/{id}/entries", this::entries, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/plans/{id}/entries", this::addMembers, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/missing", this::missing, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/mine", this::own, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(base + "/mine/{id}/amount", this::setOwnAmount, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(base + "/entries/{id}", this::changeAmount, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(base + "/entries/{id}", this::removeEntry, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/entries/{id}/waive", this::waive, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(base + "/entries/{id}/waive", this::unwaive, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                base + "/entries/{id}/payment-code", this::paymentCode, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                base + "/entries/{id}/reported-paid",
                ctx -> reportPaid(ctx, true),
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.delete(
                base + "/entries/{id}/reported-paid",
                ctx -> reportPaid(ctx, false),
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(base + "/entries/{id}/payments", this::payments, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/entries/{id}/payments", this::pay, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(
                base + "/entries/{id}/payments/{bookingId}",
                this::undoPayment,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans",
            methods = HttpMethod.GET,
            summary = "List the dues plans paid into the accounts the caller reads",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesPlan[].class)))
    private void plans(Context ctx) {
        ctx.json(dues.plans(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans",
            methods = HttpMethod.POST,
            summary = "Set up a dues plan and make an entry for every member it takes in",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesPlanRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDuesPlan.class)))
    private void create(Context ctx) {
        var request = ctx.bodyAsClass(FinanceDuesPlanRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(dues.create(
                        StationSession.from(ctx),
                        FinanceDuesService.DuesTarget.of(request.accountId(), request.partnerAccountId()),
                        request.draft(),
                        request.payers()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/event",
            methods = HttpMethod.POST,
            summary =
                    "Ask a fee for one date of an appointment, or for an event group, of those accepted, following the sign-ups",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceEventDuesRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDuesPlan.class)))
    private void createForEvent(Context ctx) {
        var request = ctx.bodyAsClass(FinanceEventDuesRequest.class);
        var target = FinanceDuesService.DuesTarget.of(request.accountId(), request.partnerAccountId());
        Integer groupId = request.eventGroupId();
        if (groupId != null) {
            ctx.status(HttpStatus.CREATED)
                    .json(eventDues.createForGroup(
                            StationSession.from(ctx), target, request.draft(), groupId, request.requestedFrom()));
            return;
        }
        LocalDate eventDate = request.eventDate();
        Integer eventId = request.eventId();
        if (eventDate == null || eventId == null) throw FinanceRefusal.DUES_EVENT_DATE_INVALID.raise();
        ctx.status(HttpStatus.CREATED)
                .json(eventDues.createFor(
                        StationSession.from(ctx),
                        target,
                        request.draft(),
                        eventId,
                        eventDate,
                        request.requestedFrom()));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/dates/{date}/payments",
            methods = HttpMethod.GET,
            summary = "How far each sign-up of one date of an appointment paid its fees, without amounts",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "date", type = LocalDate.class, required = true, description = "An ISO date")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = SignUpPayments.class)))
    private void paymentsOfSignUps(Context ctx) {
        var date = dateOf(ctx);
        var session = StationSession.from(ctx);
        var event = visibility.requireVisibleEvent(session, pathInt(ctx, "id"));
        authority.requireMayHandleSignUps(session, event);
        int stationId = session.stationId();
        int eventId = event.id();
        ctx.json(new SignUpPayments(
                eventDues.paymentsOf(stationId, eventId, date), partnerBilling.paymentsOf(stationId, eventId, date)));
    }

    @OpenApi(
            path = "/api/v1/event-groups/{id}/payments",
            methods = HttpMethod.GET,
            summary = "How far each accepted sign-up of an event group paid the group's fees, without amounts",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = SignUpPayments.class)))
    private void paymentsOfGroupSignUps(Context ctx) {
        var session = StationSession.from(ctx);
        var group = groups.requireEventGroup(session.stationId(), pathInt(ctx, "id"));
        if (!authority.mayHandleGroupSignUps(session, group)) throw EventRefusal.EVENTS_NOT_YOURS_TO_RUN.raise();
        ctx.json(new SignUpPayments(eventDues.groupPaymentsOf(session.stationId(), group.id()), List.of()));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/dates/{date}/partner-billings",
            methods = HttpMethod.GET,
            summary = "The sign-ups of partner stations' members per fee of one appointment date, and their billing",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "date", type = LocalDate.class, required = true, description = "An ISO date")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PartnerBilling[].class)))
    private void partnerBillings(Context ctx) {
        var session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "id");
        partnerBilling.requireOwnedEvent(session.stationId(), eventId);
        ctx.json(partnerBilling.billingsOf(session, eventId, dateOf(ctx)));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/dates/{date}/collective-invoices",
            methods = HttpMethod.POST,
            summary = "Issue a collective invoice to a partner station over its members' sign-ups to one date",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "date", type = LocalDate.class, required = true, description = "An ISO date")
            },
            requestBody =
                    @OpenApiRequestBody(
                            content =
                                    @OpenApiContent(from = PartnerSignUpBillingService.CollectiveInvoiceRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDocument.class)))
    private void billPartner(Context ctx) {
        var session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "id");
        partnerBilling.requireOwnedEvent(session.stationId(), eventId);
        var request = ctx.bodyAsClass(PartnerSignUpBillingService.CollectiveInvoiceRequest.class);
        ctx.status(HttpStatus.CREATED).json(partnerBilling.bill(session, eventId, dateOf(ctx), request));
    }

    private static LocalDate dateOf(Context ctx) {
        try {
            return LocalDate.parse(ctx.pathParam("date"));
        } catch (DateTimeParseException e) {
            throw FinanceRefusal.DUES_EVENT_DATE_INVALID.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/event",
            methods = HttpMethod.GET,
            summary =
                    "The payment requests of one date of an appointment or of an event group, paid into accounts the caller reads",
            tags = {"Finance"},
            queryParams = {
                @OpenApiParam(name = "eventId", type = Integer.class, description = "Left out for an event group"),
                @OpenApiParam(
                        name = "date",
                        type = LocalDate.class,
                        description = "An ISO date, left out for an event group"),
                @OpenApiParam(name = "eventGroupId", type = Integer.class, description = "The event group instead"),
                @OpenApiParam(
                        name = "withGroup",
                        type = Boolean.class,
                        description = "With an appointment date, also the fee of the event group it is a part of")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesPlan[].class)))
    private void plansForEvent(Context ctx) {
        if (ctx.queryParam("eventGroupId") != null) {
            int groupId = ctx.queryParamAsClass("eventGroupId", Integer.class).get();
            ctx.json(dues.plansFollowingGroup(StationSession.from(ctx), groupId));
            return;
        }
        int eventId = ctx.queryParamAsClass("eventId", Integer.class).get();
        LocalDate date;
        try {
            date = LocalDate.parse(Objects.requireNonNullElse(ctx.queryParam("date"), ""));
        } catch (DateTimeParseException e) {
            throw FinanceRefusal.DUES_EVENT_DATE_INVALID.raise();
        }
        var session = StationSession.from(ctx);
        boolean withGroup = Boolean.parseBoolean(ctx.queryParam("withGroup"));
        ctx.json(
                withGroup
                        ? dues.plansFollowingWithGroup(session, eventId, date)
                        : dues.plansFollowing(session, eventId, date));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/{id}",
            methods = HttpMethod.GET,
            summary = "One dues plan the caller reads",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesPlan.class)))
    private void plan(Context ctx) {
        ctx.json(guards.requirePlan(StationSession.from(ctx), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a dues plan; dues without payments take the new amount",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesPlanChange.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesPlan.class)))
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        var plan = guards.requirePlan(session, pathInt(ctx, "id"));
        var change = ctx.bodyAsClass(FinanceDuesPlanChange.class);
        ctx.json(dues.update(session, plan, change.draft(), change.requestedFrom()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a dues plan nothing was paid under",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        var session = StationSession.from(ctx);
        dues.delete(session, guards.requirePlan(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/{id}/entries",
            methods = HttpMethod.GET,
            summary = "The dues each member owes under a plan",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry[].class)))
    private void entries(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(dues.entries(session, guards.requirePlan(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/{id}/entries",
            methods = HttpMethod.POST,
            summary = "Add the members an audience takes in to a plan; an audience naming nobody adds every member",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RestrictionAudience.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry[].class)))
    private void addMembers(Context ctx) {
        var session = StationSession.from(ctx);
        var plan = guards.requirePlan(session, pathInt(ctx, "id"));
        ctx.json(dues.addMembers(session, plan, ctx.bodyAsClass(RestrictionAudience.class)));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/missing",
            methods = HttpMethod.GET,
            summary = "The open dues of every plan the caller reads",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry[].class)))
    private void missing(Context ctx) {
        ctx.json(dues.missing(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/mine",
            methods = HttpMethod.GET,
            summary = "The dues the caller and the members in their care owe or owed, with where to pay them",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceOwnDues[].class)))
    private void own(Context ctx) {
        ctx.json(dues.own(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}",
            methods = HttpMethod.PUT,
            summary = "Change what a member owes",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesAmount.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry.class)))
    private void changeAmount(Context ctx) {
        var session = StationSession.from(ctx);
        var entry = guards.requireEntry(session, pathInt(ctx, "id"));
        ctx.json(dues.changeAmount(
                session, entry, ctx.bodyAsClass(FinanceDuesAmount.class).amountCents()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a member's dues from their plan, as long as nothing was paid on them",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void removeEntry(Context ctx) {
        var session = StationSession.from(ctx);
        dues.removeEntry(session, guards.requireEntry(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/waive",
            methods = HttpMethod.POST,
            summary = "Let open dues go",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesWaiver.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry.class)))
    private void waive(Context ctx) {
        var session = StationSession.from(ctx);
        var entry = guards.requireEntry(session, pathInt(ctx, "id"));
        ctx.json(dues.waive(
                session, entry, ctx.bodyAsClass(FinanceDuesWaiver.class).reason()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/waive",
            methods = HttpMethod.DELETE,
            summary = "Take back that dues were let go",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry.class)))
    private void unwaive(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(dues.unwaive(session, guards.requireEntry(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/mine/{id}/amount",
            methods = HttpMethod.PUT,
            summary =
                    "Set the amount of open dues of the caller or a member in their care, where the plan lets members choose",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = OwnDuesAmount.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceOwnDues.class)))
    private void setOwnAmount(Context ctx) {
        var session = StationSession.from(ctx);
        var entry = guards.requireEntry(session, pathInt(ctx, "id"));
        ctx.json(dues.setOwnAmount(
                session, entry, ctx.bodyAsClass(OwnDuesAmount.class).amountCents()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/payment-code",
            methods = HttpMethod.GET,
            summary = "A payment code a banking app scans to pay what the caller or a member in their care still owes",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(
                        name = "amountCents",
                        type = Long.class,
                        description = "The amount, what is still owed when left out"),
                @OpenApiParam(name = "text", description = "The purpose of the transfer")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = PNG)))
    private void paymentCode(Context ctx) {
        var session = StationSession.from(ctx);
        var entry = guards.requireEntry(session, pathInt(ctx, "id"));
        var png = dues.ownCode(session, entry, amountOf(ctx), ctx.queryParam("text"));
        ctx.contentType(PNG).result(png);
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/reported-paid",
            methods = {HttpMethod.POST, HttpMethod.DELETE},
            summary = "Report a member's own open dues as paid, or take the report back",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry.class)))
    private void reportPaid(Context ctx, boolean reported) {
        var session = StationSession.from(ctx);
        var entry = guards.requireEntry(session, pathInt(ctx, "id"));
        ctx.json(dues.reportPaid(session, entry, reported));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/payments",
            methods = HttpMethod.GET,
            summary = "The bookings that paid a member's dues",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesPayment[].class)))
    private void payments(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(dues.payments(session, guards.requireEntry(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/payments",
            methods = HttpMethod.POST,
            summary = "Book a payment on open dues; payments add up",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesPaymentRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBooking.class)))
    private void pay(Context ctx) {
        var session = StationSession.from(ctx);
        var entry = guards.requireEntry(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceDuesPaymentRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(dues.pay(session, entry, request.paidOn(), request.amountCents(), request.purpose()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/payments/{bookingId}",
            methods = HttpMethod.DELETE,
            summary = "Undo a payment of dues by removing its booking",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "bookingId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void undoPayment(Context ctx) {
        var session = StationSession.from(ctx);
        var entry = guards.requireEntry(session, pathInt(ctx, "id"));
        dues.undoPayment(session, entry, pathInt(ctx, "bookingId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * A new dues plan.
     *
     * @param accountId    the own account the dues are paid into, one the caller keeps the books of; left out where
     *                     they are collected on a partner's account
     * @param categoryId   the category of income the payments are booked on, the partner's where collected there
     * @param name         what the plan is called
     * @param year         the year the dues are for
     * @param amountCents  what a member owes, in euro cents
     * @param dueOn        the day the dues are due
     * @param rates        other amounts for the members of some groups or tags
     * @param payers       who owes the dues; naming nobody means every current member
     * @param membersRaise whether a member may set their own open dues higher, no when left out
     * @param fundId       the fund of the account the dues are paid into, its first fund when left out
     * @param partnerAccountId the account of a partner station the dues are collected on instead, as this station
     *                         knows it; one shared as manager whose books the caller keeps
     */
    public record FinanceDuesPlanRequest(
            @Nullable Integer accountId,
            @Nullable Integer categoryId,
            @Nullable String name,
            int year,
            long amountCents,
            @Nullable LocalDate dueOn,
            @Nullable List<FinanceDuesRate> rates,
            @Nullable RestrictionAudience payers,
            @Nullable Boolean membersRaise,
            @Nullable Integer fundId,
            @Nullable Integer partnerAccountId) {
        DuesPlanDraft draft() {
            return new DuesPlanDraft(
                    categoryId, name, year, amountCents, dueOn, rates, Boolean.TRUE.equals(membersRaise), fundId);
        }
    }

    /**
     * A fee asked for one date of an appointment.
     *
     * @param accountId    the own account the fee is paid into, one the caller keeps the books of; left out where
     *                     it is collected on a partner's account
     * @param eventId      the appointment, left out for an event group's fee
     * @param eventDate    the date of it whose accepted sign-ups owe the fee, left out for an event group's fee
     * @param categoryId   the category of income the payments are booked on
     * @param name         what the request is called
     * @param year         the year the fee is for
     * @param amountCents  what a participant owes, in euro cents
     * @param dueOn        the day the fee is due
     * @param rates        other amounts for the members of some groups or tags
     * @param membersRaise whether a participant may set their own fee higher, no when left out
     * @param fundId       the fund of the account the fee is paid into, its first fund when left out
     * @param partnerAccountId the account of a partner station the fee is collected on instead, as this station
     *                         knows it
     * @param requestedFrom    the day from which the fee is asked of its payers, not after its due date; at once when
     *                         left out
     * @param eventGroupId     the event group whose accepted sign-ups owe the fee instead of an appointment date
     */
    public record FinanceEventDuesRequest(
            @Nullable Integer accountId,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            @Nullable Integer categoryId,
            @Nullable String name,
            int year,
            long amountCents,
            @Nullable LocalDate dueOn,
            @Nullable List<FinanceDuesRate> rates,
            @Nullable Boolean membersRaise,
            @Nullable Integer fundId,
            @Nullable Integer partnerAccountId,
            @Nullable LocalDate requestedFrom,
            @Nullable Integer eventGroupId) {
        DuesPlanDraft draft() {
            return new DuesPlanDraft(
                    categoryId, name, year, amountCents, dueOn, rates, Boolean.TRUE.equals(membersRaise), fundId);
        }
    }

    /**
     * A dues plan as changed. The account stays.
     *
     * @param categoryId   the category of income the payments are booked on
     * @param name         what the plan is called
     * @param year         the year the dues are for
     * @param amountCents  what a member owes, in euro cents
     * @param dueOn        the day the dues are due
     * @param rates        other amounts for the members of some groups or tags
     * @param membersRaise whether a member may set their own open dues higher, no when left out
     * @param requestedFrom for a fee of an appointment, the day from which it is asked, not after its due date; at
     *                      once when left out. A plan of no appointment ignores it
     */
    public record FinanceDuesPlanChange(
            @Nullable Integer categoryId,
            @Nullable String name,
            int year,
            long amountCents,
            @Nullable LocalDate dueOn,
            @Nullable List<FinanceDuesRate> rates,
            @Nullable Boolean membersRaise,
            @Nullable LocalDate requestedFrom) {
        DuesPlanDraft draft() {
            return new DuesPlanDraft(
                    categoryId, name, year, amountCents, dueOn, rates, Boolean.TRUE.equals(membersRaise));
        }
    }

    /**
     * What a member owes.
     *
     * @param amountCents the amount in euro cents
     */
    public record FinanceDuesAmount(long amountCents) {}

    /**
     * Why dues are let go.
     *
     * @param reason the reason, optional
     */
    public record FinanceDuesWaiver(@Nullable String reason) {}

    /**
     * A payment of dues.
     *
     * @param paidOn      the day the money came in
     * @param amountCents what came in, everything still owed when left out
     * @param purpose     what the statement shows, the plan's name when left out
     */
    public record FinanceDuesPaymentRequest(
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {}

    /**
     * What a member means to pay as their own dues.
     *
     * @param amountCents the amount in euro cents, never below what the plan asks of them
     */
    public record OwnDuesAmount(long amountCents) {}
}
