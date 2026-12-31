/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.MessageResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.attendance.service.AttendanceService;
import dev.chojo.ember.feature.events.entity.AwaitingMember;
import dev.chojo.ember.feature.events.entity.EventRegistration;
import dev.chojo.ember.feature.events.entity.EventRegistrationField;
import dev.chojo.ember.feature.events.entity.EventRegistrationFieldValue;
import dev.chojo.ember.feature.events.entity.MemberRegistrationStats;
import dev.chojo.ember.feature.events.entity.Places;
import dev.chojo.ember.feature.events.entity.RegistrationCount;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.entity.WhenFull;
import dev.chojo.ember.feature.events.service.AwaitingAnswers;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventMemberTableService;
import dev.chojo.ember.feature.events.service.EventReach;
import dev.chojo.ember.feature.events.service.EventRegistrationFieldService;
import dev.chojo.ember.feature.events.service.EventRegistrationService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.events.service.EventSignUpGuards;
import dev.chojo.ember.feature.events.service.FairnessScore;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.events.service.RegistrationAnswerReminder;
import dev.chojo.ember.feature.events.service.RegistrationRowLookups;
import dev.chojo.ember.feature.events.service.WithdrawalDeadlineService;
import dev.chojo.ember.feature.members.entity.MemberAbsence;
import dev.chojo.ember.feature.members.entity.MemberTable;
import dev.chojo.ember.feature.members.entity.MemberTableCellType;
import dev.chojo.ember.feature.members.entity.MemberTableColumn;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.service.FieldReader;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.MemberTableRenderer;
import dev.chojo.ember.feature.members.service.MemberTableService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.util.CsvWriter;
import dev.chojo.ember.util.DocumentName;
import dev.chojo.ember.util.DocumentWord;
import dev.chojo.ember.util.ExportedDocument;
import dev.chojo.ember.util.SafeContentDisposition;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;
import static dev.chojo.ember.feature.events.service.EventOwnership.requireOwnedEvent;

/**
 * Local routes for taking part in an event: signing up, declining, withdrawing, the manager-side
 * accept/deny decision with its fairness ranking, and the absence list an event date is planned
 * against.
 */
@Singleton
public class EventRegistrationRoutes implements Routes {
    private final EventCrudService crudService;
    private final EventRegistrationService registrationService;
    private final EventRestrictionService restrictionService;
    private final MemberNameResolver memberNameResolver;
    private final GuardianPolicy guardianPolicy;
    private final RegistrationRowLookups.Reader rowReader;
    private final AttendanceService attendanceService;
    private final EventRegistrationFieldService registrationFieldService;
    private static final Logger log = LoggerFactory.getLogger(EventRegistrationRoutes.class);
    private static final DateTimeFormatter DAY_STAMP = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final RegistrationAnswerReminder answerReminder;
    private final EventMemberTableService eventMemberTableService;
    private final MemberTableService memberTableService;
    private final MemberTableRenderer memberTableRenderer;
    private final StationService stationService;
    private final OccurrenceCalendar occurrenceCalendar;
    private final EventVisibility visibility;
    private final EventSignUpGuards signUpGuards;
    private final AwaitingAnswers awaitingAnswers;
    private final WithdrawalDeadlineService withdrawalDeadlines;
    private final EventAuthority authority;

    @Inject
    public EventRegistrationRoutes(
            EventCrudService crudService,
            EventRegistrationService registrationService,
            EventRestrictionService restrictionService,
            MemberNameResolver memberNameResolver,
            GuardianPolicy guardianPolicy,
            RegistrationRowLookups.Reader rowReader,
            AttendanceService attendanceService,
            EventRegistrationFieldService registrationFieldService,
            RegistrationAnswerReminder answerReminder,
            EventMemberTableService eventMemberTableService,
            MemberTableService memberTableService,
            MemberTableRenderer memberTableRenderer,
            StationService stationService,
            OccurrenceCalendar occurrenceCalendar,
            EventVisibility visibility,
            EventSignUpGuards signUpGuards,
            AwaitingAnswers awaitingAnswers,
            EventAuthority authority,
            WithdrawalDeadlineService withdrawalDeadlines) {
        this.authority = authority;
        this.withdrawalDeadlines = withdrawalDeadlines;
        this.signUpGuards = signUpGuards;
        this.awaitingAnswers = awaitingAnswers;
        this.occurrenceCalendar = occurrenceCalendar;
        this.crudService = crudService;
        this.visibility = visibility;
        this.stationService = stationService;
        this.registrationService = registrationService;
        this.restrictionService = restrictionService;
        this.memberNameResolver = memberNameResolver;
        this.guardianPolicy = guardianPolicy;
        this.rowReader = rowReader;
        this.attendanceService = attendanceService;
        this.registrationFieldService = registrationFieldService;
        this.answerReminder = answerReminder;
        this.eventMemberTableService = eventMemberTableService;
        this.memberTableService = memberTableService;
        this.memberTableRenderer = memberTableRenderer;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/events/registrations/mine",
                this::listMyRegistrations,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/registrations/pending",
                this::listPendingRegistrations,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/registrations/counts",
                this::listRegistrationCounts,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/registrations/awaiting",
                this::listAwaitingAnswer,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/registrations/{id}/status",
                this::updateRegistrationStatus,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/{eventId}/sign-up-places",
                this::places,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/registrations/queue",
                this::moveToQueue,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/registrations/{id}/queue-position",
                this::moveInQueue,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.delete(
                prefix + "/events/registrations/{id}",
                this::withdrawRegistration,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/registrations/{id}/undo",
                this::undoWithdrawal,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/registrations/{id}/answer",
                this::changeAnswer,
                StationPermission.USER,
                StationModule.EVENTS);

        routes.get(
                prefix + "/events/{eventId}/registration-stats",
                this::getRegistrationStats,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/{eventId}/registration-fields",
                this::listRegistrationFields,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/{eventId}/registration-fields",
                this::setRegistrationFields,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/registrations/{id}/fields",
                this::updateRegistrationFields,
                StationPermission.USER,
                StationModule.EVENTS);

        routes.get(
                prefix + "/events/{eventId}/registration-table/columns",
                this::tableColumns,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{eventId}/registration-table",
                this::drawTable,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{eventId}/registration-table/export.csv",
                this::exportTableCsv,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{eventId}/registration-table/export.pdf",
                this::exportTablePdf,
                StationPermission.USER,
                StationPermission.EVENT_REGISTRATION,
                StationModule.EVENTS);

        routes.get(
                prefix + "/events/{eventId}/registrations",
                this::listRegistrations,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{eventId}/register", this::register, StationPermission.USER, StationModule.EVENTS);
        routes.post(prefix + "/events/{eventId}/decline", this::decline, StationPermission.USER, StationModule.EVENTS);

        routes.get(
                prefix + "/events/{id}/absences",
                this::listAbsencesForDate,
                StationPermission.EVENT_EDIT,
                StationPermission.ATTENDANCE_EDIT,
                StationModule.EVENTS);
    }

    /** The shared reads for a list about these members, see {@link RegistrationRowLookups}. */
    private RegistrationRowLookups lookupsFor(Collection<Integer> memberIds) {
        return rowReader.forMembers(memberIds);
    }

    /**
     * Maps a registration to its response, resolving the member's display name, identity, and creator.
     */
    private RegistrationResponse toRegistrationResponse(Context ctx, EventRegistration r) {
        var answers = registrationFieldService.findValues(r.id());
        var hidden = registrationFieldService.hiddenFieldIds(r.eventId(), readsAnswersOf(ctx, r));
        var lookups = lookupsFor(List.of(r.memberId()));
        return toRegistrationResponse(
                lookups,
                closesOn(lookups, r, new ClosingCache()),
                registrationService.queueRanksOf(List.of(r.id())),
                r,
                answers.stream()
                        .filter(v -> !hidden.contains(v.fieldId()))
                        .map(v -> new EventRegistrationFieldValue(v.fieldId(), v.value()))
                        .toList(),
                EventRegistrationFieldService.owesAnswer(
                        r.status(), registrationFieldService.requiredFieldIds(r.eventId()), answers));
    }

    /**
     * Whether this reader may read the answers an appointment keeps for its organisers.
     *
     * <p>Whoever runs the appointment collected them, which is whoever edits every appointment and the
     * managers of its category, and the household they are about gave them. Everybody else is answered
     * without them, which is filtered here rather than in the browser so that a direct call cannot read
     * them either.
     */
    private boolean readsAnswersOf(Context ctx, EventRegistration registration) {
        var session = StationSession.from(ctx);
        if (session.hasPermission(StationPermission.EVENT_EDIT)) return true;
        if (guardianPolicy.mayActFor(session.user(), registration.memberId())) return true;
        return crudService
                .findById(registration.eventId())
                .map(event -> authority.mayManage(session, event))
                .orElse(false);
    }

    /**
     * When sign-up for the date of a registration closes, each appointment and date worked out once
     * for the list and each station's clock read once.
     */
    private @Nullable Instant closesOn(RegistrationRowLookups lookups, EventRegistration r, ClosingCache cache) {
        return cache.closes()
                .computeIfAbsent(new EventDay(r.eventId(), r.eventDate()), day -> lookups.event(day.eventId())
                        .filter(event -> event.registrationDeadline().isSet())
                        .flatMap(event -> event.registrationClosesOn(
                                day.date(),
                                cache.zones().computeIfAbsent(event.stationId(), occurrenceCalendar::zoneOf))))
                .orElse(null);
    }

    /** What a list of registrations has worked out about closing times so far. */
    private record ClosingCache(Map<EventDay, Optional<Instant>> closes, Map<Integer, ZoneId> zones) {
        ClosingCache() {
            this(new HashMap<>(), new HashMap<>());
        }
    }

    private record EventDay(int eventId, LocalDate date) {}

    private static RegistrationResponse toRegistrationResponse(
            RegistrationRowLookups lookups,
            @Nullable Instant closesAt,
            Map<Integer, Integer> queueRanks,
            EventRegistration r,
            List<EventRegistrationFieldValue> fields,
            boolean answersMissing) {
        var display = lookups.member(r.memberId());
        return new RegistrationResponse(
                r.id(),
                r.eventId(),
                r.memberId(),
                display.name(),
                display.identity(),
                r.eventDate(),
                r.status(),
                r.createdAt(),
                lookups.createdByName(r.createdBy()),
                fields,
                lookups.eventName(r.eventId()),
                answersMissing,
                r.fromField(),
                r.fromField() ? lookups.namingField(r) : null,
                r.agreementWithdrawnAt(),
                r.gaveUpPlace(),
                r.statusChangedAt(),
                queueRanks.get(r.id()),
                closesAt);
    }

    /**
     * Maps a whole list of registrations without reading anything once per row.
     *
     * <p>Every answer is read in one query and the members in one more. Each appointment, its hidden
     * and required questions and the questions it asked on a date are read once for the list rather
     * than once per registration. Names and identities come from the member caches, which read a
     * member they have not seen before once and answer every later row from memory.
     */
    private List<RegistrationResponse> toRegistrationResponses(Context ctx, List<EventRegistration> registrations) {
        var answers = registrationFieldService.findValuesByRegistration(
                registrations.stream().map(EventRegistration::id).toList());
        var lookups = lookupsFor(
                registrations.stream().map(EventRegistration::memberId).toList());
        var queueRanks = registrationService.queueRanksOf(registrations.stream()
                .filter(r -> r.status() == RegistrationStatus.QUEUED)
                .map(EventRegistration::id)
                .toList());
        var session = StationSession.from(ctx);
        boolean runsTheEvents = session.hasPermission(StationPermission.EVENT_EDIT);
        var household = runsTheEvents ? Set.<Integer>of() : Set.copyOf(guardianPolicy.household(session.user()));
        @Nullable EventReach reach = runsTheEvents || registrations.isEmpty() ? null : authority.reachOf(session);
        var hiddenByEvent = new HashMap<Integer, Set<Integer>>();
        var requiredByEvent = new HashMap<Integer, Set<Integer>>();
        var closes = new ClosingCache();
        return registrations.stream()
                .map(r -> {
                    boolean reads = runsTheEvents
                            || household.contains(r.memberId())
                            || managesCategoryOf(reach, lookups, r.eventId());
                    var hidden = reads
                            ? Set.<Integer>of()
                            : hiddenByEvent.computeIfAbsent(
                                    r.eventId(), eventId -> registrationFieldService.hiddenFieldIds(eventId, false));
                    var required =
                            requiredByEvent.computeIfAbsent(r.eventId(), registrationFieldService::requiredFieldIds);
                    var carried = answers.getOrDefault(r.id(), List.of());
                    return toRegistrationResponse(
                            lookups,
                            closesOn(lookups, r, closes),
                            queueRanks,
                            r,
                            carried.stream()
                                    .filter(v -> !hidden.contains(v.fieldId()))
                                    .map(v -> new EventRegistrationFieldValue(v.fieldId(), v.value()))
                                    .toList(),
                            EventRegistrationFieldService.owesAnswer(r.status(), required, carried));
                })
                .toList();
    }

    /**
     * Whether the reader manages the category of a registration's appointment, read from the reach the list
     * worked out once.
     */
    private static boolean managesCategoryOf(@Nullable EventReach reach, RegistrationRowLookups lookups, int eventId) {
        if (reach == null) return false;
        return reach.mayManage(
                lookups.event(eventId).map(StationEvent::categoryId).orElse(null));
    }

    /**
     * Resolves and authorises the member id a register or decline call targets, defaulting to the caller.
     * Whoever runs the appointment may name anybody, as {@link EventSignUpGuards#requireTarget} lets an
     * event manager do.
     */
    private int resolveTargetMemberId(StationSession session, EventRegisterRequest req, boolean runsTheEvent) {
        Integer named = req.memberId();
        if (runsTheEvent && named != null) {
            if (named != session.member().id()) authority.requireMemberHere(session.stationId(), named);
            return named;
        }
        return signUpGuards.requireTarget(session, named);
    }

    /**
     * Whether the caller runs the appointment or handles its sign-ups, who withdraws a member after the withdrawal
     * deadline as well.
     */
    private boolean runsOrHandles(StationSession session, StationEvent event) {
        return session.hasPermission(StationPermission.EVENT_MANAGER) || authority.mayHandleSignUps(session, event);
    }

    /**
     * Whether the reader runs this appointment's list: an event manager, or a manager of its category. They
     * sign up others, and past the deadline.
     */
    private boolean runsTheEvent(StationSession session, StationEvent event) {
        return session.hasPermission(StationPermission.EVENT_MANAGER)
                || authority.managesCategory(session, authority.effectiveCategory(event));
    }

    @OpenApi(
            path = "/api/v1/events/registrations/awaiting",
            methods = HttpMethod.GET,
            summary = "Dates still waiting on an answer from the reader or anyone they answer for",
            tags = {"Events"},
            description = "One entry per appointment and date, naming everyone in the household who still "
                    + "owes an answer for it, soonest deadline first. Each member is listed at the soonest "
                    + "date of a series they have not answered. Only appointments open to that person are "
                    + "listed, and only while sign-up for the date is still open.",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AwaitingAnswer[].class)))
    private void listAwaitingAnswer(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var household = guardianPolicy.household(session.user());

        var byDate = new LinkedHashMap<AwaitedDate, AwaitingAnswer>();
        for (var row : awaitingAnswers.find(household)) {
            if (!restrictionService.canRegister(
                    row.eventId(), row.memberId(), session.user().permissions())) {
                continue;
            }
            var entry = byDate.computeIfAbsent(
                    new AwaitedDate(row.eventId(), row.eventDate()),
                    key -> new AwaitingAnswer(
                            key.eventId(),
                            row.name(),
                            key.date(),
                            row.startTime(),
                            row.registrationClosesAt(),
                            row.categoryId(),
                            new ArrayList<>()));
            entry.members().add(new AwaitingMember(row.memberId(), memberNameResolver.called(row.memberId())));
        }
        ctx.json(List.copyOf(byDate.values()));
    }

    private record AwaitedDate(int eventId, LocalDate date) {}

    /** A date of an appointment still waiting on an answer, and everyone in the household who owes one. */
    public record AwaitingAnswer(
            int eventId,
            String name,
            LocalDate eventDate,
            Instant startTime,
            Instant registrationClosesAt,
            @Nullable Integer categoryId,
            List<AwaitingMember> members) {}

    @OpenApi(
            path = "/api/v1/events/registrations/mine",
            methods = HttpMethod.GET,
            summary = "List my registrations",
            tags = {"Events"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegistrationResponse[].class)))
    private void listMyRegistrations(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var registrations = new ArrayList<EventRegistration>();
        for (int memberId : guardianPolicy.household(session.user())) {
            registrations.addAll(registrationService.findByMember(memberId));
        }
        ctx.json(toRegistrationResponses(ctx, registrations));
    }

    @OpenApi(
            path = "/api/v1/events/registrations/pending",
            methods = HttpMethod.GET,
            summary = "List pending registrations",
            tags = {"Events"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegistrationResponse[].class)))
    private void listPendingRegistrations(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var reach = authority.reachOf(session);
        List<EventRegistration> regs;
        if (reach.handlesEverySignUp()) {
            regs = registrationService.findPendingByStation(session.stationId());
        } else if (reach.categoryIds().isEmpty()) {
            throw EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE.raise();
        } else {
            regs = registrationService.findPendingByStationInCategories(session.stationId(), reach.categoryIds());
        }
        ctx.json(toRegistrationResponses(ctx, regs));
    }

    /**
     * Registration history and fairness ranking. Both sides of the category choice stay boxed: an
     * int on one side would unbox the category of an event that has none and answer 500.
     */
    @OpenApi(
            path = "/api/v1/events/{eventId}/registration-stats",
            methods = HttpMethod.GET,
            summary = "Registration history and fairness ranking for an event's members",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(name = "categoryId", type = Integer.class),
                @OpenApiParam(name = "months", type = Integer.class)
            },
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = RegistrationStatsResponse[].class)))
    private void getRegistrationStats(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        var event = visibility.requireVisibleEvent(session, eventId);
        authority.requireMayHandleSignUps(session, event);
        String catParam = ctx.queryParam("categoryId");
        Integer categoryId = catParam != null ? Integer.valueOf(catParam) : event.categoryId();
        String monthsParam = ctx.queryParam("months");
        int months = monthsParam != null ? Integer.parseInt(monthsParam) : 12;

        var stats = registrationService.findStatsByEvent(eventId, categoryId, months);
        ctx.json(stats.stream().map(this::toRegistrationStats).toList());
    }

    /** A member's registration history with their fairness score, for the registration screen's ranking. */
    private RegistrationStatsResponse toRegistrationStats(MemberRegistrationStats s) {
        String name = memberNameResolver.called(s.memberId());
        var fairness = FairnessScore.of(s);
        return new RegistrationStatsResponse(
                s.memberId(),
                name != null ? name : "#" + s.memberId(),
                s.registered(),
                s.accepted(),
                s.denied(),
                s.declined(),
                fairness.acceptRate(),
                Objects.toString(s.lastDenied(), null),
                fairness.priority(),
                fairness.score());
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/registration-fields",
            methods = HttpMethod.GET,
            summary = "List the questions an event asks of everyone registering",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventRegistrationField[].class)))
    private void listRegistrationFields(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        visibility.requireVisibleEvent(session, eventId);
        ctx.json(registrationFieldService.findByEvent(eventId));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/registration-fields",
            methods = HttpMethod.PUT,
            summary = "Replace the questions an event asks of everyone registering",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            requestBody =
                    @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationFieldDefinitionsRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MessageResponse.class)))
    private void setRegistrationFields(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        var event = requireOwnedEvent(crudService, eventId, session);
        authority.requireMayManage(session, event);
        if (crudService.isEventGroupPart(eventId))
            throw EventRefusal.EVENT_GROUP_PART_QUESTIONS_FROM_EVENT_GROUP.raise();
        var req = ctx.bodyAsClass(RegistrationFieldDefinitionsRequest.class);
        var fields = req.fields() == null ? List.<RegistrationFieldDefinition>of() : req.fields();
        answerReminder.replaceQuestions(
                eventId,
                fields.stream().map(RegistrationFieldDefinition::toDraft).toList());
        ctx.json(new MessageResponse("Registration fields updated"));
    }

    @OpenApi(
            path = "/api/v1/events/registrations/{id}/fields",
            methods = HttpMethod.PUT,
            summary = "Change the answers of a registration",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationFieldsRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegistrationResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void updateRegistrationFields(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int registrationId = pathInt(ctx, "id");
        var registration = registrationService
                .findById(registrationId)
                .orElseThrow(EventRefusal.EVENT_REGISTRATION_NOT_HERE_ON_FIELD_CHANGE::raise);
        var event = requireOwnedEvent(crudService, registration.eventId(), session);
        requireAnswerAuthor(session, event, registration);

        var req = ctx.bodyAsClass(RegistrationFieldsRequest.class);
        registrationFieldService.replaceAnswers(
                registration.eventId(), registrationId, answersOf(req.fields()), readsAnswersOf(ctx, registration));
        ctx.json(toRegistrationResponse(ctx, registration));
    }

    /**
     * Answers belong to the member who registered. They may change them, as may whoever manages
     * that member and anyone allowed to decide registrations.
     *
     * <p>Whoever runs the appointment may change them too, the managers of its category included. They
     * are the one the answers were collected for: a shirt size typed wrong or a lift offered to somebody
     * else is theirs to put right, and asking the member to correct it while the list is being read from
     * is how a wrong answer stays wrong.
     */
    private void requireAnswerAuthor(StationSession session, StationEvent event, EventRegistration registration) {
        if (session.hasPermission(StationPermission.EVENT_EDIT)) return;
        if (guardianPolicy.mayActFor(session.user(), registration.memberId())) return;
        if (!authority.mayHandleSignUps(session, event)) {
            throw EventRefusal.REGISTRATION_ANSWERS_NOT_YOURS.raise();
        }
    }

    /**
     * The columns somebody may put on this appointment's table: the station's own questions, and the
     * appointment's.
     */
    @OpenApi(
            path = "/api/v1/events/{eventId}/registration-table/columns",
            methods = HttpMethod.GET,
            summary = "List the columns a registration table may show",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = TableColumnsResponse.class)))
    private void tableColumns(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        var event = visibility.requireVisibleEvent(session, eventId);
        authority.requireMayHandleSignUps(session, event);
        var questions = eventMemberTableService.offerableQuestions(eventId, readsHiddenAnswers(session, event));
        ctx.json(new TableColumnsResponse(
                memberTableService.offerableColumns(FieldReader.elsewhere(session)),
                questions.entrySet().stream()
                        .map(entry -> new QuestionColumn(
                                entry.getKey(),
                                entry.getValue().label(),
                                entry.getValue().type()))
                        .toList()));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/registration-table",
            methods = HttpMethod.POST,
            summary = "Draw the registration table of one date",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationTableRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberTable.class)))
    private void drawTable(Context ctx) {
        ctx.json(tableOf(ctx));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/registration-table/export.csv",
            methods = HttpMethod.POST,
            summary = "Export the registration table of one date as CSV",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationTableRequest.class)),
            responses = @OpenApiResponse(status = "200"))
    private void exportTableCsv(Context ctx) {
        var session = StationSession.from(ctx);
        var event = requireOwnedEvent(crudService, pathInt(ctx, "eventId"), session);
        authority.requireMayHandleSignUps(session, event);
        var station = stationService
                .findById(session.stationId())
                .orElseThrow(EventRefusal.STATION_NOT_HERE_FOR_REGISTRATION_CSV::raise);
        ctx.contentType(ExportedDocument.CSV_TYPE);
        ctx.header("Content-Disposition", registrationsName(station, event.name(), ctx, "csv"));
        ctx.result(ExportedDocument.textBytes(
                memberTableRenderer.toCsv(tableOf(ctx), station, CsvWriter.Separator.of(ctx.queryParam("separator")))));
    }

    /** A registration list belongs to one appointment on one day, and shows both. */
    private String registrationsName(Station station, String eventName, Context ctx, String extension) {
        String language = StationFormat.languageOf(station);
        String filename = DocumentName.of(
                extension,
                DocumentWord.REGISTRATIONS.in(language),
                DocumentName.part(eventName),
                tableDate(ctx).format(DAY_STAMP));
        return SafeContentDisposition.build(SafeContentDisposition.Disposition.ATTACHMENT, filename);
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/registration-table/export.pdf",
            methods = HttpMethod.POST,
            summary = "Export the registration table of one date as PDF",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationTableRequest.class)),
            responses = @OpenApiResponse(status = "200"))
    private void exportTablePdf(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        var event = requireOwnedEvent(crudService, eventId, session);
        authority.requireMayHandleSignUps(session, event);
        var station = stationService
                .findById(session.stationId())
                .orElseThrow(EventRefusal.STATION_NOT_HERE_FOR_REGISTRATION_SHEET::raise);
        var table = tableOf(ctx);
        try {
            var pdf = memberTableRenderer.toPdf(
                    table,
                    station,
                    event.name(),
                    tableDate(ctx).format(DAY_STAMP),
                    NameParts.of(session.user().account()).official());
            ctx.contentType("application/pdf");
            ctx.header("Content-Disposition", registrationsName(station, event.name(), ctx, "pdf"));
            ctx.result(pdf);
        } catch (Exception e) {
            log.error("Failed to render the registration table of event {}", eventId, e);
            throw EventRefusal.REGISTRATION_SHEET_NOT_DRAWN.raise();
        }
    }

    private MemberTable tableOf(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        var event = visibility.requireVisibleEvent(session, eventId);
        authority.requireMayHandleSignUps(session, event);
        var station = stationService
                .findById(event.stationId())
                .orElseThrow(EventRefusal.STATION_NOT_HERE_FOR_REGISTRATION_TABLE::raise);
        var req = ctx.bodyAsClass(RegistrationTableRequest.class);
        var columns = req.columns() == null
                ? List.<MemberTableColumn>of()
                : req.columns().stream().filter(MemberTableColumn::isWellFormed).toList();
        return eventMemberTableService.table(
                station,
                eventId,
                tableDate(ctx),
                columns,
                FieldReader.elsewhere(session),
                readsHiddenAnswers(session, event));
    }

    /**
     * Which day the table is about. A registration belongs to one occurrence, so a table without a
     * day would be a table of every occurrence at once.
     */
    private LocalDate tableDate(Context ctx) {
        var req = ctx.bodyAsClass(RegistrationTableRequest.class);
        if (req.date() == null || req.date().isBlank()) {
            throw EventRefusal.REGISTRATION_TABLE_NEEDS_A_DAY.raise();
        }
        return LocalDate.parse(req.date());
    }

    /** Whether the reader reads the answers kept for whoever runs the appointment. */
    private boolean readsHiddenAnswers(StationSession session, StationEvent event) {
        return authority.mayManage(session, event);
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/registrations",
            methods = HttpMethod.GET,
            summary = "List the registrations of an event, of one date where one is given",
            tags = {"Events"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegistrationResponse[].class)))
    private void listRegistrations(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        visibility.requireVisibleEvent(session, eventId);
        String dateStr = ctx.queryParam("date");
        var regs = dateStr != null
                ? registrationService.findByEventAndDate(eventId, LocalDate.parse(dateStr))
                : registrationService.findByEvent(eventId);
        ctx.json(toRegistrationResponses(ctx, regs));
    }

    /**
     * Registers for an event. The deadline does not bind whoever runs the event: they are keeping
     * its list, and somebody who rang up late is still somebody who is coming.
     */
    @OpenApi(
            path = "/api/v1/events/{eventId}/register",
            methods = HttpMethod.POST,
            summary = "Register for an event",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventRegisterRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = RegistrationResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void register(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        var req = ctx.bodyAsClass(EventRegisterRequest.class);

        var event = requireOwnedEvent(crudService, eventId, session);
        LocalDate date = resolveEventDate(req, event);
        if (!event.requiresRegistration()) {
            throw EventRefusal.EVENT_TAKES_NO_REGISTRATIONS.raise();
        }

        boolean runsTheEvent = runsTheEvent(session, event);
        if (!runsTheEvent && occurrenceCalendar.registrationClosed(event, date)) {
            throw EventRefusal.REGISTRATION_CLOSED.raise();
        }

        int memberId = resolveTargetMemberId(session, req, runsTheEvent);

        boolean isManagerRegistration =
                req.memberId() != null && req.memberId() != session.member().id() && runsTheEvent;
        if (!isManagerRegistration
                && !restrictionService.canRegister(
                        eventId, memberId, session.user().permissions())) {
            throw EventRefusal.MEMBER_NOT_INVITED_TO_EVENT.raise();
        }

        var answers = registrationFieldService.resolveAnswers(eventId, answersOf(req.fields()));

        boolean autoAccept = !event.requiresConfirmation();
        Integer createdBy = memberId != session.member().id() ? session.member().id() : null;
        var registration = registrationService.register(
                eventId, memberId, date, autoAccept, createdBy, isManagerRegistration, req.whenFull());
        registrationFieldService.persistAnswers(registration.id(), answers);
        ctx.status(HttpStatus.CREATED).json(toRegistrationResponse(ctx, registration));
    }

    /**
     * Reads the submitted answers into a map keyed by question, keeping the last entry when a
     * question is sent twice.
     */
    static Map<Integer, String> answersOf(@Nullable List<EventRegistrationFieldValue> fields) {
        if (fields == null) return Map.of();
        var answers = new LinkedHashMap<Integer, String>();
        for (var field : fields) {
            answers.put(field.fieldId(), field.value());
        }
        return answers;
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/decline",
            methods = HttpMethod.POST,
            summary = "Decline an event",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventRegisterRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = EventRegistration.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void decline(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        var req = ctx.bodyAsClass(EventRegisterRequest.class);

        var event = visibility.requireVisibleEvent(session, eventId);
        LocalDate date = resolveEventDate(req, event);

        int memberId = resolveTargetMemberId(session, req, runsTheEvent(session, event));

        if (!runsOrHandles(session, event)) withdrawalDeadlines.requireOpenFor(eventId, memberId, date);
        Integer createdBy = memberId != session.member().id() ? session.member().id() : null;
        ctx.status(HttpStatus.CREATED).json(registrationService.decline(eventId, memberId, date, createdBy));
    }

    @OpenApi(
            path = "/api/v1/events/registrations/counts",
            methods = HttpMethod.GET,
            summary = "List registration counts per event",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegistrationCount[].class)))
    private void listRegistrationCounts(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(visibility.keepVisible(
                session, registrationService.findCountsByStation(session.stationId()), RegistrationCount::eventId));
    }

    @OpenApi(
            path = "/api/v1/events/registrations/{id}/status",
            methods = HttpMethod.PUT,
            summary = "Accept or deny a registration",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = StatusUpdateRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = MessageResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void updateRegistrationStatus(Context ctx) {
        int id = pathInt(ctx, "id");
        var req = ctx.bodyAsClass(StatusUpdateRequest.class);
        if (req.status() != RegistrationStatus.ACCEPTED && req.status() != RegistrationStatus.DENIED) {
            throw EventRefusal.REGISTRATION_DECISION_UNKNOWN.raise();
        }
        var session = StationSession.from(ctx);
        var registration = registrationService
                .findById(id)
                .orElseThrow(EventRefusal.EVENT_REGISTRATION_NOT_HERE_ON_STATUS_CHANGE::raise);
        var event = requireOwnedEvent(crudService, registration.eventId(), session);
        authority.requireMayHandleSignUps(session, event);
        boolean changed = req.status() == RegistrationStatus.ACCEPTED
                ? registrationService.accept(id, Boolean.TRUE.equals(req.overLimit()))
                : registrationService.updateStatus(id, req.status());
        if (!changed) throw EventRefusal.EVENT_REGISTRATION_STATUS_NOT_CHANGED.raise();
        ctx.json(new MessageResponse("Status updated"));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/sign-up-places",
            methods = HttpMethod.GET,
            summary = "How many places a date of an appointment has, how many are taken and how many wait",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = Places.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void places(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int eventId = pathInt(ctx, "eventId");
        visibility.requireVisibleEvent(session, eventId);
        ctx.json(registrationService.placesOf(eventId, placesDate(ctx.queryParam("date"))));
    }

    /** The date the places are asked for, refusing a missing or malformed one. */
    private static LocalDate placesDate(@Nullable String value) {
        if (value == null || value.isBlank()) throw EventRefusal.PLACES_DATE_NOT_A_DATE.raise();
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw EventRefusal.PLACES_DATE_NOT_A_DATE.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/events/registrations/queue",
            methods = HttpMethod.POST,
            summary = "Put sign-ups waiting for a decision onto the waiting list",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QueueRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegistrationResponse[].class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void moveToQueue(Context ctx) {
        var req = ctx.bodyAsClass(QueueRequest.class);
        var ids = req.registrationIds() == null ? List.<Integer>of() : req.registrationIds();
        var reach = authority.reachOf(StationSession.from(ctx));
        for (int id : ids) authority.requireMayHandleSignUps(reach, requireOwnRegistration(ctx, id));
        ctx.json(toRegistrationResponses(ctx, registrationService.moveToQueue(ids)));
    }

    @OpenApi(
            path = "/api/v1/events/registrations/{id}/queue-position",
            methods = HttpMethod.PUT,
            summary = "Move a sign-up to another place in line on the waiting list",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QueuePositionRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void moveInQueue(Context ctx) {
        int id = pathInt(ctx, "id");
        var position = ctx.bodyAsClass(QueuePositionRequest.class).position();
        if (position == null) throw EventRefusal.QUEUE_POSITION_MISSING.raise();
        authority.requireMayHandleSignUps(StationSession.from(ctx), requireOwnRegistration(ctx, id));
        registrationService.moveInQueue(id, position);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Refuses a registration that is gone or belongs to an appointment of another station.
     *
     * @return the appointment it belongs to
     */
    private StationEvent requireOwnRegistration(Context ctx, int id) {
        var registration = registrationService
                .findById(id)
                .orElseThrow(EventRefusal.EVENT_REGISTRATION_NOT_HERE_ON_STATUS_CHANGE::raise);
        return requireOwnedOrNotFound(ctx, registration.eventId(), crudService::findById, StationEvent::stationId);
    }

    @OpenApi(
            path = "/api/v1/events/registrations/{id}/answer",
            methods = HttpMethod.PUT,
            summary = "Change whether somebody is coming",
            description = "While registration is open a member changes their own answer, and so does "
                    + "whoever looks after them. Once it has closed only the people who run the event can, "
                    + "because the list has been counted on by then. Coming back after declining is a "
                    + "fresh answer rather than the old place restored: an event that confirms its list "
                    + "confirms this one too, so nobody keeps a place they gave up. The few minutes "
                    + "straight after giving one up are the exception, and have their own route: a "
                    + "misclick put right at once is not a change of mind.",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AnswerRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void changeAnswer(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        var req = ctx.bodyAsClass(AnswerRequest.class);
        var registration =
                registrationService.findById(id).orElseThrow(EventRefusal.EVENT_REGISTRATION_NOT_HERE_ON_ANSWER::raise);
        var event = requireOwnedEvent(crudService, registration.eventId(), session);
        occurrenceCalendar.dateToAnswerFor(event, registration.eventDate());

        boolean manages = guardianPolicy.mayActFor(session.user(), registration.memberId());
        boolean handles = runsOrHandles(session, event);
        if (!manages && !handles) {
            throw EventRefusal.ANSWER_NOT_YOURS_TO_GIVE.raise();
        }

        boolean closed = occurrenceCalendar.registrationClosed(event, registration.eventDate());
        if (closed && !handles) {
            throw EventRefusal.REGISTRATION_CLOSED_ON_ANSWER_CHANGE.raise();
        }

        if (!req.attending()) {
            if (!handles) withdrawalDeadlines.requireOpen(event.id(), registration.eventDate(), registration.status());
            if (!registrationService.refuse(id)) throw EventRefusal.EVENT_REGISTRATION_NOT_REFUSED.raise();
            ctx.status(HttpStatus.NO_CONTENT);
            return;
        }
        if (!registrationService.answerComing(id, handles && !manages, req.whenFull())) {
            throw EventRefusal.EVENT_REGISTRATION_NOT_CONFIRMED.raise();
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Sign-ups to put onto the waiting list.
     *
     * @param registrationIds the registrations, each waiting for a decision
     */
    public record QueueRequest(List<Integer> registrationIds) {}

    /**
     * A place in line on the waiting list.
     *
     * @param position the place, 1 moving up next; beyond the end goes last
     */
    public record QueuePositionRequest(@Nullable Integer position) {}

    /**
     * Whether somebody is coming.
     *
     * @param attending whether they are coming
     * @param whenFull  what whoever runs the appointment chose for somebody else on a full date, or null
     */
    public record AnswerRequest(boolean attending, @Nullable WhenFull whenFull) {}

    @OpenApi(
            path = "/api/v1/events/registrations/{id}",
            methods = HttpMethod.DELETE,
            summary = "Withdraw a registration",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = WithdrawalResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void withdrawRegistration(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        var reg = registrationService
                .findById(id)
                .orElseThrow(EventRefusal.EVENT_REGISTRATION_NOT_HERE_ON_WITHDRAWAL::raise);
        var event = requireOwnedEvent(crudService, reg.eventId(), session);
        requireMayAnswerFor(session, event, reg.memberId());
        if (!runsOrHandles(session, event)) withdrawalDeadlines.requireOpen(event.id(), reg.eventDate(), reg.status());

        if (!registrationService.withdraw(id)) {
            throw EventRefusal.EVENT_REGISTRATION_NOT_WITHDRAWN.raise();
        }
        ctx.json(new WithdrawalResponse(Instant.now().plus(EventRegistrationService.UNDO_WINDOW)));
    }

    /**
     * Taking a withdrawal back, for as long as it may be taken back.
     *
     * <p>Whoever could give the answer can take it back, which is the same question asked at the same
     * door. Past the window this is a plain refusal: there is nothing here to put back, and the
     * member registers again the ordinary way if the appointment still takes answers.
     */
    @OpenApi(
            path = "/api/v1/events/registrations/{id}/undo",
            methods = HttpMethod.POST,
            summary = "Take a withdrawal back",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "204"))
    private void undoWithdrawal(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        var reg = registrationService.findById(id).orElseThrow(EventRefusal.EVENT_REGISTRATION_NOT_HERE_ON_UNDO::raise);
        var event = requireOwnedEvent(crudService, reg.eventId(), session);
        requireMayAnswerFor(session, event, reg.memberId());

        if (!registrationService.undoWithdrawal(id)) {
            throw EventRefusal.WITHDRAWAL_NO_LONGER_UNDONE.raise();
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Whether this session may answer for that member: themselves, somebody in their care, or
     * anybody where they keep the list, as an event manager or whoever handles the appointment's sign-ups.
     */
    private void requireMayAnswerFor(StationSession session, StationEvent event, int memberId) {
        if (!guardianPolicy.mayActFor(session.user(), memberId)
                && !session.hasPermission(StationPermission.EVENT_MANAGER)
                && !authority.mayHandleSignUps(session, event)) {
            throw EventRefusal.WITHDRAWAL_NOT_YOURS_TO_ANSWER.raise();
        }
    }

    /**
     * @param undoUntil the moment the withdrawal stops being something that can be taken back, so the
     *         page can offer it for exactly as long as the server would accept it
     */
    public record WithdrawalResponse(Instant undoUntil) {}

    @OpenApi(
            path = "/api/v1/events/{id}/absences",
            methods = HttpMethod.GET,
            summary = "List absent members for a given date",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date"),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = AbsentMemberResponse[].class)))
    private void listAbsencesForDate(Context ctx) {
        StationSession session = StationSession.from(ctx);
        String dateStr = ctx.queryParam("date");
        LocalDate date = dateStr != null ? LocalDate.parse(dateStr) : LocalDate.now();
        var absences = attendanceService.findAbsencesByStationOnDate(session.stationId(), date);
        var lookups = lookupsFor(absences.stream().map(MemberAbsence::memberId).toList());
        ctx.json(absences.stream()
                .map(a -> {
                    var display = lookups.member(a.memberId());
                    return new AbsentMemberResponse(
                            a.memberId(),
                            display.name(),
                            display.identity(),
                            a.absentFrom(),
                            a.absentUntil(),
                            a.reason());
                })
                .toList());
    }

    /** The day a registration or a decline is filed against, refused where the appointment is not on it. */
    private LocalDate resolveEventDate(EventRegisterRequest req, StationEvent event) {
        LocalDate requested = req.eventDate() == null ? null : LocalDate.parse(req.eventDate());
        return occurrenceCalendar.dateToAnswerFor(event, requested);
    }

    public record RegistrationResponse(
            int id,
            int eventId,
            int memberId,
            String memberName,
            @Nullable MemberIdentity memberIdentity,
            LocalDate eventDate,
            RegistrationStatus status,
            Instant createdAt,
            @Nullable String createdByName,
            List<EventRegistrationFieldValue> fields,
            /**
             * What the appointment is called. Carried on the registration because the reader cannot always
             * look it up: an appointment made by the association above the station lives on the
             * association's own station, so a station-side list matching the id against its own events
             * finds nothing and shows somebody a registration for something it cannot name.
             */
            @Nullable String eventName,
            /**
             * Whether the appointment asks something this registration has not answered, which is
             * what a question added after somebody registered leaves behind.
             */
            boolean answersMissing,
            /**
             * Whether this place is held because a question of the appointment names the member,
             * which is a place nobody can give back from the list.
             */
            boolean fromField,
            /** The question that names them, where one does. */
            @Nullable String fieldName,
            /**
             * When a signed agreement one of the appointment's documents to bring asked for was withdrawn
             * while the registration stood, which flags it for whoever runs the appointment; null where none
             * was, or once it was signed anew.
             */
            @Nullable Instant agreementWithdrawnAt,
            /**
             * Whether the member gave up a place they held or asked for, which is an answer they gave
             * and is shown as one, where any other withdrawal leaves no answer at all.
             */
            boolean placeGivenUp,
            /** When the registration got its current status, such as when the member declined. */
            Instant statusChangedAt,
            /** The place in line on the waiting list, 1 moves up next; null where the registration does not wait. */
            @Nullable Integer queuePosition,
            /**
             * When sign-up for the date of this registration closes, on the station's clock; null where
             * no deadline applies.
             */
            @Nullable Instant registrationClosesAt) {}

    /**
     * A sign-up for an appointment date.
     *
     * @param eventDate the date, needed for a series
     * @param memberId  the member signed up, or null for the caller
     * @param fields    the answers to the appointment's questions
     * @param whenFull  what whoever runs the appointment chose for somebody else on a full date; null
     *                  asks them first, and is all a member answering for themselves can send
     */
    public record EventRegisterRequest(
            String eventDate,
            Integer memberId,
            List<EventRegistrationFieldValue> fields,
            @Nullable WhenFull whenFull) {}

    public record RegistrationFieldsRequest(List<EventRegistrationFieldValue> fields) {}

    public record RegistrationFieldDefinitionsRequest(List<RegistrationFieldDefinition> fields) {}

    /**
     * A decision on a registration.
     *
     * @param status    ACCEPTED or DENIED
     * @param overLimit whether an acceptance goes beyond the limit of a full date; without it a full date
     *                  refuses
     */
    public record StatusUpdateRequest(
            RegistrationStatus status, @Nullable Boolean overLimit) {}

    public record RegistrationStatsResponse(
            int memberId,
            String memberName,
            int registered,
            int accepted,
            int denied,
            int declined,
            double acceptRate,
            @Nullable String lastDenied,
            String priority,
            double fairnessScore) {}

    public record AbsentMemberResponse(
            int memberId,
            String memberName,
            @Nullable MemberIdentity memberIdentity,
            LocalDate absentFrom,
            LocalDate absentUntil,
            @Nullable String reason) {}

    /**
     * What may go on this appointment's table.
     *
     * @param member    what the station knows about a person, already cut to this reader
     * @param questions what this appointment asked, minus anything kept from the room
     */
    public record TableColumnsResponse(List<MemberTable.MemberTableHeader> member, List<QuestionColumn> questions) {}

    /** One of an appointment's own questions, offered as a column. */
    public record QuestionColumn(int fieldId, String label, MemberTableCellType type) {}

    /**
     * @param date    the day the table is about, because a registration belongs to one
     * @param columns the columns asked for, which may name more than this reader may read
     */
    public record RegistrationTableRequest(String date, List<MemberTableColumn> columns) {}
}
