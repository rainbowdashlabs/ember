/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.content.entity.BlockAudience;
import dev.chojo.ember.feature.events.entity.BatchFieldEntry;
import dev.chojo.ember.feature.events.entity.BatchRequest;
import dev.chojo.ember.feature.events.entity.BatchRow;
import dev.chojo.ember.feature.events.entity.ChangeNotice;
import dev.chojo.ember.feature.events.entity.ChangePreview;
import dev.chojo.ember.feature.events.entity.DatedEvent;
import dev.chojo.ember.feature.events.entity.EditScope;
import dev.chojo.ember.feature.events.entity.EventDraft;
import dev.chojo.ember.feature.events.entity.EventLink;
import dev.chojo.ember.feature.events.entity.EventLinks;
import dev.chojo.ember.feature.events.entity.EventQuestionSettings;
import dev.chojo.ember.feature.events.entity.EventRegistrationOpening;
import dev.chojo.ember.feature.events.entity.EventSummary;
import dev.chojo.ember.feature.events.entity.IntervalConfig;
import dev.chojo.ember.feature.events.entity.IntervalType;
import dev.chojo.ember.feature.events.entity.OccurrenceRule;
import dev.chojo.ember.feature.events.entity.PickerEvent;
import dev.chojo.ember.feature.events.entity.PickerMode;
import dev.chojo.ember.feature.events.entity.QueueOrder;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationCalendar;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.entity.UpcomingEventOccurrence;
import dev.chojo.ember.feature.events.service.BatchEventService;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventChangeNotifier;
import dev.chojo.ember.feature.events.service.EventChangePreviewService;
import dev.chojo.ember.feature.events.service.EventCopyService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventEditScopeService;
import dev.chojo.ember.feature.events.service.EventExportService;
import dev.chojo.ember.feature.events.service.EventFieldRegistrationService;
import dev.chojo.ember.feature.events.service.EventOccurrenceService;
import dev.chojo.ember.feature.events.service.EventReach;
import dev.chojo.ember.feature.events.service.EventReminderService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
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

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.feature.events.service.EventOwnership.requireOwnedEvent;

/**
 * Local routes for the event entity itself: the station-wide listings, create/read/update/delete,
 * restrictions, reminders, batch creation and the PDF export. Calling off lives in
 * {@link EventCancellationRoutes}, participation in
 * {@link EventRegistrationRoutes}, the categories, breaks and fields an event is described by in
 * {@link EventStructureRoutes}.
 *
 * <p>This class owns {@code GET /events/{id}}, which matches any single-segment value after
 * {@code /events}. Javalin answers a request with the first registered handler that matches, so
 * {@link EventStructureRoutes} - which registers the literal {@code /events/categories},
 * {@code /events/breaks}, {@code /events/field-names} and {@code /events/overview-fields} reads -
 * must be bound before this class.
 */
@Singleton
public class EventRoutes implements Routes {
    private final EventCrudService crudService;
    private final EventOccurrenceService occurrenceService;
    private final EventRestrictionService restrictionService;
    private final EventReminderService reminderService;
    private final BatchEventService batchEventService;
    private final GuardianPolicy guardianPolicy;
    private final EventExportService eventExportService;
    private final EventTemplateService templateService;
    private final EventFieldRegistrationService fieldRegistrationService;
    private final OccurrenceCalendar occurrenceCalendar;
    private final EventVisibility visibility;
    private final EventEditScopeService scopeService;
    private final EventChangeNotifier changeNotifier;
    private final EventChangePreviewService previewService;
    private final EventCopyService copyService;
    private final EventAuthority authority;

    @Inject
    public EventRoutes(
            EventCrudService crudService,
            EventOccurrenceService occurrenceService,
            EventRestrictionService restrictionService,
            EventReminderService reminderService,
            BatchEventService batchEventService,
            GuardianPolicy guardianPolicy,
            EventExportService eventExportService,
            EventTemplateService templateService,
            EventFieldRegistrationService fieldRegistrationService,
            OccurrenceCalendar occurrenceCalendar,
            EventVisibility visibility,
            EventEditScopeService scopeService,
            EventChangeNotifier changeNotifier,
            EventChangePreviewService previewService,
            EventCopyService copyService,
            EventAuthority authority) {
        this.authority = authority;
        this.previewService = previewService;
        this.copyService = copyService;
        this.scopeService = scopeService;
        this.changeNotifier = changeNotifier;
        this.occurrenceCalendar = occurrenceCalendar;
        this.visibility = visibility;
        this.crudService = crudService;
        this.fieldRegistrationService = fieldRegistrationService;
        this.occurrenceService = occurrenceService;
        this.restrictionService = restrictionService;
        this.reminderService = reminderService;
        this.batchEventService = batchEventService;
        this.guardianPolicy = guardianPolicy;
        this.eventExportService = eventExportService;
        this.templateService = templateService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/events", this::list, StationPermission.USER, StationModule.EVENTS);
        routes.get(
                prefix + "/events/search",
                this::searchPicker,
                StationPermission.PAGE_EDIT,
                StationPermission.NEWS_EDIT,
                StationPermission.KNOWLEDGE_EDIT,
                StationModule.EVENTS);
        routes.get(prefix + "/events/upcoming", this::listUpcoming, StationPermission.USER, StationModule.EVENTS);
        routes.get(prefix + "/events/past", this::listPast, StationPermission.USER, StationModule.EVENTS);
        routes.get(prefix + "/events/paged", this::listPaged, StationPermission.USER, StationModule.EVENTS);
        routes.get(prefix + "/events/today", this::listToday, StationPermission.USER, StationModule.EVENTS);
        routes.post(
                prefix + "/events",
                this::create,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);

        routes.post(
                prefix + "/events/export",
                this::exportPdf,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);

        routes.get(
                prefix + "/events/restrictions",
                this::listAllRestrictions,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/eligible-members",
                this::listEligibleMembers,
                StationPermission.USER,
                StationModule.EVENTS);

        routes.post(
                prefix + "/events/batch",
                this::batchCreate,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/batch/generate-dates",
                this::generateDates,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);

        routes.get(prefix + "/events/{id}", this::get, StationPermission.USER, StationModule.EVENTS);
        routes.get(prefix + "/events/{id}/next-date", this::getNextDate, StationPermission.USER, StationModule.EVENTS);
        routes.get(
                prefix + "/events/{id}/date-deadlines",
                this::getDateDeadlines,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/{id}",
                this::update,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/{id}/queue-order",
                this::setQueueOrder,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{id}/change-notice",
                this::sendChangeNotice,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.get(prefix + "/events/{id}/links", this::getLinks, StationPermission.USER, StationModule.EVENTS);
        routes.post(
                prefix + "/events/{id}/change-notice/preview",
                this::previewChangeNotice,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.delete(
                prefix + "/events/{id}",
                this::delete,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);

        routes.get(
                prefix + "/events/{id}/restrictions",
                this::getRestrictions,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/{id}/restrictions",
                this::setRestrictions,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);

        routes.get(prefix + "/events/{id}/reminders", this::getReminders, StationPermission.USER, StationModule.EVENTS);
        routes.put(
                prefix + "/events/{id}/reminders",
                this::setReminders,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
    }

    @OpenApi(
            path = "/api/v1/events",
            methods = HttpMethod.GET,
            summary = "List events with optional server-side filters",
            tags = {"Events"},
            queryParams = {
                @OpenApiParam(name = "categoryId", type = Integer.class, description = "Filter by category ID"),
                @OpenApiParam(
                        name = "requiresRegistration",
                        type = Boolean.class,
                        description = "Filter by registration requirement")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventSummary[].class)))
    private void list(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var filter = parseCategoryFilter(ctx);
        List<Integer> memberIds = resolveVisibleMemberIds(session);
        var events = crudService.findFilteredForMembers(
                session.stationId(), memberIds, filter.categoryId(), filter.requiresRegistration());
        ctx.json(occurrenceService.summaries(session.stationId(), events));
    }

    /**
     * Parses the optional category and registration-requirement filters shared by the event listings.
     */
    private CategoryFilter parseCategoryFilter(Context ctx) {
        String catParam = ctx.queryParam("categoryId");
        Integer categoryId = catParam != null ? Integer.valueOf(catParam) : null;
        String regParam = ctx.queryParam("requiresRegistration");
        Boolean requiresRegistration = regParam != null ? Boolean.valueOf(regParam) : null;
        return new CategoryFilter(categoryId, requiresRegistration);
    }

    /**
     * The event picker of the content blocks.
     *
     * <p>A block shows the same thing to every reader of its content, so it is offered only what
     * every one of them may see, whoever is picking. A station page ({@code scope=PUBLIC}, the
     * default) is read by anybody and is offered the events on the public calendar. A news or wiki
     * article ({@code scope=MEMBERS}) is read by the station's members and is offered every event
     * kept to nobody in particular, internal ones included. Nothing here reaches beyond what every
     * member sees, so the scope needs no right of its own.
     */
    @OpenApi(
            path = "/api/v1/events/search",
            methods = HttpMethod.GET,
            summary = "Search the events a content block may name",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PickerEvent[].class)))
    private void searchPicker(Context ctx) {
        StationSession session = StationSession.from(ctx);
        String q = ctx.queryParam("q");
        var mode = parsePickerMode(ctx.queryParam("mode"));
        int requested = ctx.queryParamAsClass("limit", Integer.class).getOrDefault(10);
        int limit = Math.clamp(requested, 1, 20);
        var audience = BlockAudience.named(ctx.queryParam("scope"));
        ctx.json(crudService.searchEventPicker(session.stationId(), audience, q, mode, limit));
    }

    /**
     * Reads the picker's time-window filter, falling back to upcoming events when the parameter
     * is absent or names no known mode.
     */
    private PickerMode parsePickerMode(@Nullable String modeParam) {
        if (modeParam == null) return PickerMode.FUTURE;
        try {
            return PickerMode.valueOf(modeParam.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return PickerMode.FUTURE;
        }
    }

    @OpenApi(
            path = "/api/v1/events/today",
            methods = HttpMethod.GET,
            summary = "List today's events",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventSummary[].class)))
    private void listToday(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(occurrenceService.findTodayEvents(session.stationId()).stream()
                .map(EventSummary::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/events/upcoming",
            methods = HttpMethod.GET,
            summary = "List upcoming event occurrences with server-side filters and pagination",
            tags = {"Events"},
            queryParams = {
                @OpenApiParam(name = "categoryId", type = Integer.class, description = "Filter by category ID"),
                @OpenApiParam(
                        name = "requiresRegistration",
                        type = Boolean.class,
                        description = "Filter by registration requirement"),
                @OpenApiParam(
                        name = "registrationOpen",
                        type = Boolean.class,
                        description = "Keep only dates that can still be signed up for: registration required, "
                                + "deadline not passed, not closed days before the date, date not called off"),
                @OpenApiParam(
                        name = "notBegun",
                        type = Boolean.class,
                        description = "Leave out the dates of today that have already begun"),
                @OpenApiParam(
                        name = "search",
                        description = "Free-text search over event name, description and field answers, "
                                + "members by name (case-insensitive)"),
                @OpenApiParam(
                        name = "limit",
                        type = Integer.class,
                        description = "Max number of occurrences (default 10)"),
                @OpenApiParam(name = "offset", type = Integer.class, description = "Pagination offset (default 0)"),
                @OpenApiParam(name = "from", description = "Earliest date to list, ISO yyyy-MM-dd (default today)"),
                @OpenApiParam(name = "to", description = "Latest date to list, ISO yyyy-MM-dd"),
                @OpenApiParam(
                        name = "seriesTo",
                        description = "Latest date a repeating appointment is listed on, ISO yyyy-MM-dd; one-time "
                                + "appointments are then listed however far away they are (still within to). "
                                + "Without it one window applies to both kinds")
            },
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = UpcomingEventOccurrence[].class)))
    private void listUpcoming(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(occurrenceService.findUpcomingOccurrences(
                session.stationId(), resolveVisibleMemberIds(session), parseOccurrenceQuery(ctx)));
    }

    @OpenApi(
            path = "/api/v1/events/past",
            methods = HttpMethod.GET,
            summary = "List event occurrences before today, newest first",
            tags = {"Events"},
            queryParams = {
                @OpenApiParam(name = "categoryId", type = Integer.class, description = "Filter by category ID"),
                @OpenApiParam(
                        name = "requiresRegistration",
                        type = Boolean.class,
                        description = "Filter by registration requirement"),
                @OpenApiParam(
                        name = "search",
                        description = "Free-text search over event name, description and field answers, "
                                + "members by name (case-insensitive)"),
                @OpenApiParam(
                        name = "limit",
                        type = Integer.class,
                        description = "Max number of occurrences (default 10)"),
                @OpenApiParam(name = "offset", type = Integer.class, description = "Pagination offset (default 0)"),
                @OpenApiParam(name = "from", description = "Earliest date to list, ISO yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Latest date to list, ISO yyyy-MM-dd (default yesterday)")
            },
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = UpcomingEventOccurrence[].class)))
    private void listPast(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(occurrenceService.findPastOccurrences(
                session.stationId(), resolveVisibleMemberIds(session), parseOccurrenceQuery(ctx)));
    }

    @OpenApi(
            path = "/api/v1/events/paged",
            methods = HttpMethod.GET,
            summary = "List events with the dates they next fall on and last fell on, split into current and past",
            tags = {"Events"},
            queryParams = {
                @OpenApiParam(
                        name = "state",
                        description = "current for events that still come round, past for the rest (default current)"),
                @OpenApiParam(name = "kind", description = "one_time or repeating, both kinds when absent"),
                @OpenApiParam(name = "categoryId", type = Integer.class, description = "Filter by category ID"),
                @OpenApiParam(
                        name = "requiresRegistration",
                        type = Boolean.class,
                        description = "Filter by registration requirement"),
                @OpenApiParam(
                        name = "search",
                        description = "Free-text search over event name, description and field answers, "
                                + "members by name (case-insensitive)"),
                @OpenApiParam(name = "limit", type = Integer.class, description = "Max number of events (default 10)"),
                @OpenApiParam(name = "offset", type = Integer.class, description = "Pagination offset (default 0)"),
                @OpenApiParam(name = "from", description = "Earliest ordering date to list, ISO yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Latest ordering date to list, ISO yyyy-MM-dd"),
                @OpenApiParam(
                        name = "managed",
                        type = Boolean.class,
                        description = "Only the events the caller runs: every event for whoever edits every event,"
                                + " the events of the managed categories for a category manager")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = DatedEvent[].class)))
    private void listPaged(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var query = new EventOccurrenceService.EventPageQuery(
                parseState(ctx.queryParam("state")), parseKind(ctx.queryParam("kind")), parseOccurrenceQuery(ctx));
        ctx.json(occurrenceService.findEventsPage(
                session.stationId(), resolveVisibleMemberIds(session), query, runBy(ctx, session)));
    }

    /**
     * Which appointments a list keeps: all of them, or where the list asks for those the caller runs
     * ({@code managed=true}, as the page that manages appointments does), only those of the categories the
     * caller manages unless they edit every appointment.
     */
    private Predicate<StationEvent> runBy(Context ctx, StationSession session) {
        if (!Boolean.parseBoolean(ctx.queryParam("managed"))) return event -> true;
        var reach = authority.reachOf(session);
        if (reach.editsEvery()) return event -> true;
        return event -> reach.mayManage(authority.effectiveCategory(event));
    }

    /** The filters, the window of days and the page that the three event listings all read alike. */
    private EventOccurrenceService.OccurrenceQuery parseOccurrenceQuery(Context ctx) {
        var filter = parseCategoryFilter(ctx);
        boolean registrationOpen = Boolean.parseBoolean(ctx.queryParam("registrationOpen"));
        return new EventOccurrenceService.OccurrenceQuery(
                filter.categoryId(),
                registrationOpen ? Boolean.TRUE : filter.requiresRegistration(),
                registrationOpen,
                ctx.queryParam("search"),
                parseDate(ctx.queryParam("from")),
                parseDate(ctx.queryParam("to")),
                ctx.queryParamAsClass("limit", Integer.class).getOrDefault(10),
                ctx.queryParamAsClass("offset", Integer.class).getOrDefault(0),
                Boolean.parseBoolean(ctx.queryParam("notBegun")),
                parseDate(ctx.queryParam("seriesTo")));
    }

    /** An optional date bound, absent where the parameter was not sent or was sent empty. */
    private static @Nullable LocalDate parseDate(@Nullable String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw EventRefusal.EVENT_LIST_BOUNDS_NOT_DATES.raise();
        }
    }

    /**
     * Reads which half of the appointments a page asks for, falling back to the ones still to come
     * where the parameter is absent or names no known state.
     */
    private static EventOccurrenceService.EventState parseState(@Nullable String value) {
        if (value == null) return EventOccurrenceService.EventState.CURRENT;
        try {
            return EventOccurrenceService.EventState.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return EventOccurrenceService.EventState.CURRENT;
        }
    }

    /**
     * Reads which kind of appointment a page asks for, answering null for both of them where the
     * parameter is absent or names no known kind.
     */
    private static EventOccurrenceService.@Nullable EventKind parseKind(@Nullable String value) {
        if (value == null) return null;
        try {
            return EventOccurrenceService.EventKind.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @OpenApi(
            path = "/api/v1/events",
            methods = HttpMethod.POST,
            summary = "Create an event",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = StationEvent.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void create(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(EventRequest.class);
        validate(req);
        authority.requireMayFile(session, req.categoryId());
        Integer eventTemplateId = req.eventTemplateId();
        var template =
                eventTemplateId == null ? null : templateService.requireOwn(session.stationId(), eventTemplateId);
        var source = copySource(session, req.copiedFromEventId());
        var eventType = req.eventType();
        EventCrudService.requireUsableRepeatEnd(eventType, req.startTime(), req.repeatUntil(), req.repeatCount());
        var event = crudService.createWithoutEvent(
                session.stationId(),
                req.name(),
                req.description(),
                eventType,
                req.dayOfWeek(),
                req.startTime(),
                req.endTime(),
                req.templateId(),
                Boolean.TRUE.equals(req.requiresRegistration()),
                Objects.requireNonNullElse(req.registrationDeadline(), RegistrationDeadline.none()),
                Boolean.TRUE.equals(req.requiresConfirmation()),
                req.categoryId(),
                req.registrationLimit(),
                req.minRegistrations(),
                req.thresholdDays());
        applyAudiences(event.id(), req);
        if (template != null) templateService.copyInto(template, event.id());
        if (source != null) copyService.copyInto(source, event.id());
        var withEnd = crudService
                .setRepeatEnd(event.id(), req.repeatUntil(), req.repeatCount())
                .orElse(event);
        crudService.announceCreated(session.stationId(), withEnd);

        ctx.status(HttpStatus.CREATED).json(withEnd);
    }

    /**
     * The appointment a new one is copied from, where it names one: of the caller's station and one
     * they may see, or the copy is refused before anything is written.
     */
    private @Nullable StationEvent copySource(StationSession session, @Nullable Integer copiedFromEventId) {
        if (copiedFromEventId == null) return null;
        return copyService.requireSource(
                session.stationId(), copiedFromEventId, event -> visibility.canSee(session, event));
    }

    @OpenApi(
            path = "/api/v1/events/{id}",
            methods = HttpMethod.GET,
            summary = "Get an event",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = StationEvent.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void get(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        ctx.json(visibility.requireVisibleEvent(session, id));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/queue-order",
            methods = HttpMethod.PUT,
            summary = "Set how the waiting lists of an appointment's dates are ordered",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QueueOrderRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = StationEvent.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setQueueOrder(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        authority.requireMayManage(session, requireOwnedEvent(crudService, id, session));
        var req = ctx.bodyAsClass(QueueOrderRequest.class);
        var order = req.queueOrder() == null ? QueueOrder.TIME : req.queueOrder();
        ctx.json(crudService.setQueueOrder(id, order).orElseThrow(EventRefusal.EVENT_NOT_HERE::raise));
    }

    /**
     * How the waiting lists of an appointment's dates are ordered.
     *
     * @param queueOrder by sign-up time or by fairness score; null for by time
     */
    public record QueueOrderRequest(@Nullable QueueOrder queueOrder) {}

    /**
     * The next day this appointment falls on, today counting as next.
     *
     * <p>Asked of the server rather than worked out from the appointment's weekday, because only
     * the server knows the rule it repeats by, the weeks the station is off, and the date the series
     * runs to. A page that worked it out itself could only step a week at a time, which named the
     * wrong day for everything repeating less often than weekly and offered a sign-up for a day the
     * appointment does not happen.
     */
    @OpenApi(
            path = "/api/v1/events/{id}/next-date",
            methods = HttpMethod.GET,
            summary = "The next day an appointment falls on",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = NextDate.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getNextDate(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        var event = visibility.requireVisibleEvent(session, id);
        ctx.json(new NextDate(occurrenceCalendar.dateInView(event).orElse(null)));
    }

    /**
     * The moments of one date of an appointment, as the server places them on the station's clock:
     * when sign-up closes and when the minimum of sign-ups is checked. A screen showing the date reads
     * them here rather than working them out from the rules.
     *
     * <p>Without a date the date a screen is read for is taken, see
     * {@link OccurrenceCalendar#dateInView(StationEvent)}. A one-time appointment answers for its own
     * date; a series refuses a day it does not fall on.
     */
    @OpenApi(
            path = "/api/v1/events/{id}/date-deadlines",
            methods = HttpMethod.GET,
            summary = "When sign-up for a date of an appointment closes and when its minimum is checked",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = LocalDate.class),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = DateDeadlines.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getDateDeadlines(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var event = visibility.requireVisibleEvent(session, pathInt(ctx, "id"));
        var calendar = occurrenceCalendar.forStation(event.stationId());
        var date = deadlineDate(event, calendar, EventStructureRoutes.askedDate(ctx));
        if (date == null) {
            ctx.json(new DateDeadlines(null, null, null));
            return;
        }
        ctx.json(new DateDeadlines(
                date,
                event.registrationClosesOn(date, calendar.zone()).orElse(null),
                event.thresholdOn(date, calendar.zone()).orElse(null)));
    }

    /**
     * The date the moments are read for. A one-time appointment has only its own, whatever was asked.
     * A series answers for a date it falls on, a called-off one or one in a break included, since the
     * page of such a date still shows it; a day it does not fall on is refused.
     */
    private static @Nullable LocalDate deadlineDate(
            StationEvent event, StationCalendar calendar, @Nullable LocalDate asked) {
        if (!event.isRecurring()) {
            return calendar.ruleOf(event).map(OccurrenceRule::first).orElse(null);
        }
        if (asked == null) return calendar.dateInView(event).orElse(null);
        if (calendar.check(event, asked) == StationCalendar.DateCheck.NOT_AN_OCCURRENCE) {
            throw EventRefusal.REGISTRATION_DAY_NOT_AN_OCCURRENCE.raise();
        }
        return asked;
    }

    @OpenApi(
            path = "/api/v1/events/{id}",
            methods = HttpMethod.PUT,
            summary = "Update an event",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = StationEvent.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void update(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var current = requireOwnedEvent(crudService, pathInt(ctx, "id"), session);
        var req = ctx.bodyAsClass(EventRequest.class);
        validate(req);
        authority.requireMayRefile(authority.reachOf(session), current, req.categoryId());
        changeNotifier.requireValid(req.changeNotice());
        var saved = scopeService.save(current, draftOf(req), Objects.requireNonNullElse(req.scope(), EditScope.ALL));
        if (!crudService.isEventGroupPart(saved.id())) applyAudiences(saved.id(), req);
        fieldRegistrationService.reconcile(saved.id());
        var answer = crudService.findById(saved.id()).orElse(saved);
        if (answer.id() == current.id()) changeNotifier.tellChanged(current, answer, req.changeNotice());
        ctx.json(answer);
    }

    /**
     * The appointments this one took dates from and gave dates to, as far as the reader may see them.
     */
    @OpenApi(
            path = "/api/v1/events/{id}/links",
            methods = HttpMethod.GET,
            summary = "The appointments an appointment took dates from and gave dates to",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventLinks.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getLinks(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var event = visibility.requireVisibleEvent(session, pathInt(ctx, "id"));
        var links = scopeService.linksOf(event.id());
        var continues = links.continues();
        var seen = continues == null
                ? List.<EventLink>of()
                : visibility.keepVisible(session, List.of(continues), EventLink::eventId);
        ctx.json(new EventLinks(
                seen.isEmpty() ? null : seen.getFirst(),
                visibility.keepVisible(session, links.continuations(), EventLink::eventId)));
    }

    /**
     * What saving the editor's draft would send, for the save dialog to show before anything is saved.
     */
    @OpenApi(
            path = "/api/v1/events/{id}/change-notice/preview",
            methods = HttpMethod.POST,
            summary = "Count who saving an appointment would tell",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ChangePreview.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void previewChangeNotice(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var current = requireOwnedEvent(crudService, pathInt(ctx, "id"), session);
        authority.requireMayManage(session, current);
        var req = ctx.bodyAsClass(EventRequest.class);
        validate(req);
        var scope = Objects.requireNonNullElse(req.scope(), EditScope.ALL);
        ctx.json(previewService.preview(current, draftOf(req), scope));
    }

    /**
     * Notifies the people an appointment that took over dates of another one concerns, once the editor
     * saved every part of it: a moved start always, and the change where the editor chose to.
     */
    @OpenApi(
            path = "/api/v1/events/{id}/change-notice",
            methods = HttpMethod.POST,
            summary = "Tell the people an appointment concerns that it changed",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ChangeNotice.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void sendChangeNotice(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var event = requireOwnedEvent(crudService, pathInt(ctx, "id"), session);
        authority.requireMayManage(session, event);
        changeNotifier.tellContinued(event, ctx.bodyAsClass(ChangeNotice.class));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /** The settings of the appointment itself, as the editor sent them. */
    private static EventDraft draftOf(EventRequest req) {
        return new EventDraft(
                req.name(),
                req.description(),
                req.eventType(),
                req.dayOfWeek(),
                req.startTime(),
                req.endTime(),
                req.templateId(),
                Boolean.TRUE.equals(req.requiresRegistration()),
                Objects.requireNonNullElse(req.registrationDeadline(), RegistrationDeadline.none()),
                Boolean.TRUE.equals(req.requiresConfirmation()),
                req.categoryId(),
                req.isPublic(),
                req.registrationLimit(),
                req.minRegistrations(),
                req.thresholdDays(),
                req.repeatUntil(),
                req.repeatCount());
    }

    @OpenApi(
            path = "/api/v1/events/{id}",
            methods = HttpMethod.DELETE,
            summary = "Delete an event",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void delete(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        authority.requireMayManage(session, requireOwnedEvent(crudService, id, session));
        if (crudService.delete(id)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw EventRefusal.EVENT_NOT_HERE_ON_DELETE.raise();
        }
    }

    private @Nullable List<Integer> resolveVisibleMemberIds(StationSession session) {
        return EventVisibility.memberIdsSeenBy(session, guardianPolicy);
    }

    /**
     * Writes both audiences of an event from a create or update request.
     *
     * <p>An absent selection clears the audience rather than leaving the old one standing: the
     * editor always sends what it holds, and a request that omits an audience means it is empty.
     * The combination mode is only touched where a selection came with one, because that is the only
     * case in which the caller has an opinion about it.
     */
    private void applyAudiences(int eventId, EventRequest req) {
        RestrictionSelection restriction = req.restriction();
        restrictionService.setRestrictions(eventId, restriction != null ? restriction : RestrictionSelection.empty());
        if (restriction != null) {
            restrictionService.updateRestrictionMode(eventId, restriction.mode());
        }

        RestrictionSelection viewRestriction = req.viewRestriction();
        restrictionService.setViewRestrictions(
                eventId, viewRestriction != null ? viewRestriction : RestrictionSelection.empty());
        if (viewRestriction != null) {
            restrictionService.updateViewRestrictionMode(eventId, viewRestriction.mode());
        }
    }

    private void validate(EventRequest req) {
        if (req.name() == null || req.name().isBlank()) throw EventRefusal.EVENT_NEEDS_A_NAME.raise();
        if (req.startTime() == null || req.endTime() == null) throw EventRefusal.EVENT_NEEDS_A_TIME.raise();
        if (req.eventType() == null) throw EventRefusal.EVENT_NEEDS_A_KIND.raise();
    }

    /**
     * Whom the reader may sign up for each appointment they can see, themselves and the people they
     * answer for. An appointment open to none of them is listed with nobody rather than left out.
     */
    @OpenApi(
            path = "/api/v1/events/eligible-members",
            methods = HttpMethod.GET,
            summary = "List whom the reader may register per event",
            tags = {"Events"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = EventRegistrationOpening[].class)))
    private void listEligibleMembers(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(restrictionService.registrationOpenings(
                crudService.findByStation(session.stationId()),
                guardianPolicy.household(session.user()),
                session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/restrictions",
            methods = HttpMethod.GET,
            summary = "Get event restrictions",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventRestrictions.class)))
    private void getRestrictions(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        visibility.requireVisibleEvent(session, id);
        ctx.json(audiencesOf(id));
    }

    /** Both audiences of one event, as the editor loads them. */
    private EventRestrictions audiencesOf(int eventId) {
        return new EventRestrictions(
                RestrictionAudience.of(restrictionService.findRestrictions(eventId)),
                RestrictionAudience.of(restrictionService.findViewRestrictions(eventId)));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/restrictions",
            methods = HttpMethod.PUT,
            summary = "Set event restrictions",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventRestrictions.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventRestrictions.class)))
    private void setRestrictions(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        authority.requireMayManage(session, requireOwnedEvent(crudService, id, session));
        if (crudService.isEventGroupPart(id)) throw EventRefusal.EVENT_GROUP_PART_AUDIENCE_FROM_EVENT_GROUP.raise();
        var req = ctx.bodyAsClass(EventRestrictions.class);

        var register = req.register() != null ? req.register().toSelection() : RestrictionSelection.empty();
        restrictionService.setRestrictions(id, register);
        if (register.mode() != null) {
            restrictionService.updateRestrictionMode(id, register.mode());
        }

        var view = req.view() != null ? req.view().toSelection() : RestrictionSelection.empty();
        restrictionService.setViewRestrictions(id, view);
        if (view.mode() != null) {
            restrictionService.updateViewRestrictionMode(id, view.mode());
        }

        ctx.json(audiencesOf(id));
    }

    @OpenApi(
            path = "/api/v1/events/restrictions",
            methods = HttpMethod.GET,
            summary = "List all event restrictions",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200"))
    private void listAllRestrictions(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var events = crudService.findByStation(session.stationId());
        var restrictionsMap = new HashMap<Integer, EventRestrictions>();
        for (var event : events) {
            var register = restrictionService.findRestrictions(event.id());
            var view = restrictionService.findViewRestrictions(event.id());
            if (register.hasRestrictions() || view.hasRestrictions()) {
                restrictionsMap.put(
                        event.id(),
                        new EventRestrictions(RestrictionAudience.of(register), RestrictionAudience.of(view)));
            }
        }
        ctx.json(restrictionsMap);
    }

    @OpenApi(
            path = "/api/v1/events/{id}/reminders",
            methods = HttpMethod.GET,
            summary = "List the days before an event its reminders go out",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Integer[].class)))
    private void getReminders(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        visibility.requireVisibleEvent(session, id);
        ctx.json(reminderService.findDays(id));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/reminders",
            methods = HttpMethod.PUT,
            summary = "Replace the days before an event its reminders go out",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetRemindersRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Integer[].class)))
    private void setReminders(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        authority.requireMayManage(session, requireOwnedEvent(crudService, id, session));
        var req = ctx.bodyAsClass(SetRemindersRequest.class);
        reminderService.setDays(id, req.daysBefore() != null ? req.daysBefore() : List.of());
        ctx.json(reminderService.findDays(id));
    }

    @OpenApi(
            path = "/api/v1/events/batch/generate-dates",
            methods = HttpMethod.POST,
            summary = "Work out the dates of a batch of events",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GenerateDatesRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BatchRow[].class)))
    private void generateDates(Context ctx) {
        var session = StationSession.from(ctx);
        authority.requireCreatesEvents(session);
        var req = ctx.bodyAsClass(GenerateDatesRequest.class);
        var interval = new IntervalConfig(
                req.intervalType(),
                Objects.requireNonNullElse(req.dayOfWeek(), 1),
                LocalDate.parse(req.startDate()),
                LocalDate.parse(req.endDate()),
                req.startTime() != null ? LocalTime.parse(req.startTime()) : null,
                req.endTime() != null ? LocalTime.parse(req.endTime()) : null);
        var rows = batchEventService.generateDates(
                session.stationId(), interval, Boolean.TRUE.equals(req.ignoreBreaks()), req.timeZone());
        ctx.json(rows);
    }

    @OpenApi(
            path = "/api/v1/events/batch",
            methods = HttpMethod.POST,
            summary = "Create a batch of events",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BatchCreateRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = StationEvent[].class)))
    private void batchCreate(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(BatchCreateRequest.class);
        if (req.rows() == null || req.rows().isEmpty()) {
            throw EventRefusal.BATCH_NEEDS_ROWS.raise();
        }
        authority.requireMayFile(session, req.categoryId());
        ctx.json(batchEventService.createBatch(session.stationId(), batchRequestOf(req)));
    }

    /** What the batch service is asked for, read from the request with its missing lists as empty ones. */
    private static BatchRequest batchRequestOf(BatchCreateRequest req) {
        var requestedInlineFields = req.inlineFields();
        List<BatchFieldEntry> inlineFields = requestedInlineFields != null
                ? requestedInlineFields.stream()
                        .map(BatchFieldEntryDto::toEntry)
                        .toList()
                : null;
        var batchRows = req.rows().stream()
                .map(r -> new BatchRow(
                        r.name(),
                        r.startTime(),
                        r.endTime(),
                        Objects.requireNonNullElse(r.fieldValues(), Map.<String, String>of())))
                .toList();
        return new BatchRequest(
                req.name(),
                req.description(),
                req.templateId(),
                req.categoryId(),
                inlineFields,
                batchRows,
                req.requiresRegistration(),
                req.requiresConfirmation(),
                req.registrationDeadline(),
                Objects.requireNonNullElse(req.restriction(), RestrictionSelection.empty()),
                Objects.requireNonNullElse(req.viewRestriction(), RestrictionSelection.empty()),
                req.registrationLimit(),
                req.minRegistrations(),
                req.thresholdDays(),
                req.queueOrder(),
                Objects.requireNonNullElse(req.reminderDays(), List.<Integer>of()),
                req.eventTemplateId());
    }

    @OpenApi(
            path = "/api/v1/events/export",
            methods = HttpMethod.POST,
            summary = "Export event list as PDF",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventExportRequest.class)),
            responses = @OpenApiResponse(status = "200"))
    private void exportPdf(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(EventExportRequest.class);
        String generatedBy = NameParts.of(session.user().account()).official();
        var columns = req.columns() != null
                ? req.columns().stream()
                        .map(c -> new EventExportService.ExportColumn(
                                c.type() != null ? c.type() : "builtin", c.key(), c.fieldName(), c.label()))
                        .toList()
                : List.<EventExportService.ExportColumn>of();
        var pdf = eventExportService.exportPdf(
                session.stationId(),
                new EventExportService.ExportSelection(
                        exportedCategories(authority.reachOf(session), req.categoryIds()),
                        Objects.requireNonNullElseGet(req.audience(), RestrictionAudience::empty),
                        !Boolean.FALSE.equals(req.openToAll())),
                columns,
                LocalDate.parse(req.from()),
                LocalDate.parse(req.to()),
                generatedBy);
        if (pdf.isEmpty()) {
            throw EventRefusal.EVENT_LIST_NOT_DRAWN.raise();
        }
        ctx.contentType("application/pdf");
        ctx.header("Content-Disposition", pdf.get().contentDisposition());
        ctx.result(pdf.get().bytes());
    }

    /**
     * The categories an event list is drawn for. Somebody who edits every appointment draws the categories
     * asked for, or every one where none is asked for; a category manager only the categories they manage
     * among those asked for, or all of them where none is asked for.
     *
     * @param reach     the caller's reach
     * @param requested the categories asked for, or null or empty for every one
     * @return the categories to draw, empty for every one
     */
    private static List<Integer> exportedCategories(EventReach reach, @Nullable List<Integer> requested) {
        var asked = requested == null ? List.<Integer>of() : requested;
        if (reach.editsEvery()) return asked;
        if (reach.categoryIds().isEmpty()) throw EventRefusal.EVENT_NOT_YOURS_TO_MANAGE.raise();
        if (asked.isEmpty()) return reach.categoryIds().stream().sorted().toList();
        var managed = asked.stream().filter(reach.categoryIds()::contains).toList();
        if (managed.isEmpty()) throw EventRefusal.EVENT_NOT_YOURS_TO_MANAGE.raise();
        return managed;
    }

    /**
     * An appointment as the editor writes it.
     *
     * <p>Two templates can stand behind one appointment and they are not the same thing: the
     * attendance sheet it is taken on, which it keeps, and the appointment template it was made from,
     * which it only copies its registration questions from when it is created.
     *
     * @param templateId      the attendance sheet the appointment is taken on
     * @param eventTemplateId the appointment template it is made from, read only when it is created;
     *                        it has to be one of the station's own
     * @param copiedFromEventId the appointment it is a copy of, read only when it is created; it has to
     *                        be one of the station's own the caller may see. Its files, documents to
     *                        bring and equipment needed on every date are handed to the new one
     * @param scope           which dates of a series a change applies to, read only when it is
     *                        changed; none means every date. Only one date, and one date and those
     *                        after it, save into a new appointment, whose id the answer carries
     * @param changeNotice    what the editor chose to tell the people the appointment concerns, read
     *                        only when every date is changed; a save into a new appointment notifies
     *                        them through that appointment's change notice once every part is saved
     */
    public record EventRequest(
            String name,
            @Nullable String description,
            StationEvent.EventType eventType,
            @Nullable Integer dayOfWeek,
            Instant startTime,
            Instant endTime,
            @Nullable Integer templateId,
            @Nullable Integer eventTemplateId,
            @Nullable Boolean requiresRegistration,
            @Nullable RegistrationDeadline registrationDeadline,
            @Nullable Boolean requiresConfirmation,
            @Nullable Integer categoryId,
            @Nullable RestrictionSelection restriction,
            @Nullable RestrictionSelection viewRestriction,
            @Nullable Boolean isPublic,
            @Nullable Integer registrationLimit,
            @Nullable Integer minRegistrations,
            @Nullable Integer thresholdDays,
            @Nullable LocalDate repeatUntil,
            @Nullable Integer repeatCount,
            @Nullable EditScope scope,
            @Nullable ChangeNotice changeNotice,
            @Nullable Integer copiedFromEventId) {}

    /**
     * The next day an appointment falls on, or nothing for one that has no date at all.
     *
     * @param date the day, named the way the station's own clock names it
     */
    public record NextDate(@Nullable LocalDate date) {}

    /**
     * The moments of one date of an appointment.
     *
     * @param date                 the date, null for an appointment without any date
     * @param registrationClosesAt when sign-up for it closes, null where no deadline applies
     * @param minimumCheckedAt     when its minimum of sign-ups is checked, at midnight the set days
     *                             before; the last day to reach the minimum is the day before. Null
     *                             without a minimum
     */
    public record DateDeadlines(
            @Nullable LocalDate date,
            @Nullable Instant registrationClosesAt,
            @Nullable Instant minimumCheckedAt) {}

    /**
     * Both audiences of an event, as the editor reads and writes them in one go.
     *
     * @param register who the appointment is for, everybody else sees it and cannot answer it
     * @param view     who may know it exists, everybody else never meets it anywhere
     */
    public record EventRestrictions(RestrictionAudience register, RestrictionAudience view) {}

    public record SetRemindersRequest(List<Integer> daysBefore) {}

    /**
     * What an event list is drawn for.
     *
     * @param categoryIds the categories to draw, none for every one
     * @param columns     the columns of the list, in their order
     * @param from        the first day, ISO yyyy-MM-dd
     * @param to          the last day, ISO yyyy-MM-dd
     * @param audience    the member types, groups and tags the appointments are to be meant for, by who may
     *                    sign up; none for every appointment
     * @param openToAll   whether an audience also draws the appointments for everybody, which it does
     *                    unless this is false
     */
    public record EventExportRequest(
            List<Integer> categoryIds,
            List<ExportColumnRequest> columns,
            String from,
            String to,
            @Nullable RestrictionAudience audience,
            @Nullable Boolean openToAll) {}

    public record ExportColumnRequest(String type, String key, String fieldName, String label) {}

    public record GenerateDatesRequest(
            IntervalType intervalType,
            @Nullable Integer dayOfWeek,
            String startDate,
            String endDate,
            @Nullable String startTime,
            @Nullable String endTime,
            @Nullable Boolean ignoreBreaks,
            /** The zone the times of day are meant in, as the browser names it; the station's where left out. */
            @Nullable String timeZone) {}

    /**
     * A batch of appointments as the batch screen sends it; the fields after the audiences are read as
     * {@link BatchRequest} describes them.
     */
    public record BatchCreateRequest(
            @Nullable String name,
            @Nullable String description,
            @Nullable Integer templateId,
            @Nullable Integer categoryId,
            @Nullable List<BatchFieldEntryDto> inlineFields,
            List<BatchRowEntry> rows,
            @Nullable Boolean requiresRegistration,
            @Nullable Boolean requiresConfirmation,
            @Nullable RegistrationDeadline registrationDeadline,
            @Nullable RestrictionSelection restriction,
            @Nullable RestrictionSelection viewRestriction,
            @Nullable Integer registrationLimit,
            @Nullable Integer minRegistrations,
            @Nullable Integer thresholdDays,
            @Nullable QueueOrder queueOrder,
            @Nullable List<Integer> reminderDays,
            @Nullable Integer eventTemplateId) {}

    public record BatchFieldEntryDto(
            String name,
            @Nullable FieldType fieldType,
            @Nullable EventQuestionSettings config,
            @Nullable Boolean overview,
            @Nullable Integer attendanceFieldId) {

        /** The field as every appointment of the batch asks it; what is left out reads as a plain line. */
        BatchFieldEntry toEntry() {
            var type = Objects.requireNonNullElse(fieldType, FieldType.TEXT);
            return new BatchFieldEntry(
                    name,
                    type,
                    Objects.requireNonNullElse(config, EventQuestionSettings.empty())
                            .organisers(type),
                    Boolean.TRUE.equals(overview),
                    attendanceFieldId);
        }
    }

    public record BatchRowEntry(
            @Nullable String name,
            Instant startTime,
            Instant endTime,
            @Nullable Map<String, String> fieldValues) {}

    /**
     * The optional category and registration-requirement filters shared by the event listings.
     */
    private record CategoryFilter(
            @Nullable Integer categoryId, @Nullable Boolean requiresRegistration) {}
}
