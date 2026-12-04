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
import dev.chojo.ember.feature.events.entity.AppointmentTemplateField;
import dev.chojo.ember.feature.events.entity.EventTemplate;
import dev.chojo.ember.feature.events.entity.EventTemplateFieldData;
import dev.chojo.ember.feature.events.entity.EventTemplateSettings;
import dev.chojo.ember.feature.events.entity.QueueOrder;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationTemplateField;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventTemplateRestrictionService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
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

import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

@Singleton
public class EventTemplateRoutes implements Routes {
    private final EventTemplateService eventTemplateService;
    private final EventTemplateRestrictionService restrictionService;
    private final EventAuthority authority;

    @Inject
    public EventTemplateRoutes(
            EventTemplateService eventTemplateService,
            EventTemplateRestrictionService restrictionService,
            EventAuthority authority) {
        this.eventTemplateService = eventTemplateService;
        this.restrictionService = restrictionService;
        this.authority = authority;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/event-templates",
                this::list,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationPermission.EVENT_MANAGE_TEMPLATE,
                StationModule.EVENTS);
        routes.post(prefix + "/event-templates", this::create, StationPermission.EVENT_MANAGE_TEMPLATE);
        routes.get(
                prefix + "/event-templates/{id}",
                this::get,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationPermission.EVENT_MANAGE_TEMPLATE,
                StationModule.EVENTS);
        routes.put(prefix + "/event-templates/{id}", this::update, StationPermission.EVENT_MANAGE_TEMPLATE);
        routes.delete(prefix + "/event-templates/{id}", this::delete, StationPermission.EVENT_MANAGE_TEMPLATE);
        routes.put(prefix + "/event-templates/{id}/fields", this::setFields, StationPermission.EVENT_MANAGE_TEMPLATE);
        routes.put(
                prefix + "/event-templates/{id}/registration-fields",
                this::setRegistrationFields,
                StationPermission.EVENT_MANAGE_TEMPLATE);
        routes.put(
                prefix + "/event-templates/{id}/restrictions",
                this::setRestrictions,
                StationPermission.EVENT_MANAGE_TEMPLATE);
        routes.get(
                prefix + "/event-templates/{id}/reminders",
                this::getReminders,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationPermission.EVENT_MANAGE_TEMPLATE,
                StationModule.EVENTS);
        routes.put(
                prefix + "/event-templates/{id}/reminders",
                this::setReminders,
                StationPermission.EVENT_MANAGE_TEMPLATE);
    }

    @OpenApi(
            path = "/api/v1/event-templates",
            methods = HttpMethod.GET,
            summary = "List all event templates for the current station",
            tags = {"Event Templates"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventTemplate[].class)))
    private void list(Context ctx) {
        StationSession session = StationSession.from(ctx);
        requireMayReadTemplates(session);
        ctx.json(eventTemplateService.findByStation(session.stationId()));
    }

    @OpenApi(
            path = "/api/v1/event-templates",
            methods = HttpMethod.POST,
            summary = "Create a new event template",
            tags = {"Event Templates"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CreateTemplateRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = EventTemplate.class)))
    private void create(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(CreateTemplateRequest.class);
        if (req.name() == null || req.name().isBlank()) {
            throw EventRefusal.EVENT_TEMPLATE_NEEDS_A_NAME.raise();
        }
        ctx.status(HttpStatus.CREATED).json(eventTemplateService.create(session.stationId(), req.name()));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}",
            methods = HttpMethod.GET,
            summary = "Get an event template with its fields and restrictions",
            tags = {"Event Templates"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = TemplateDetailResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void get(Context ctx) {
        int id = pathInt(ctx, "id");
        var template = requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        requireMayReadTemplates(StationSession.from(ctx));
        var reminderDays = eventTemplateService.findReminderDays(id);
        ctx.json(new TemplateDetailResponse(
                template,
                eventTemplateService.findFields(id),
                restrictionsOf(id),
                reminderDays,
                eventTemplateService.findRegistrationFields(id)));
    }

    /**
     * Refuses reading the templates to somebody who neither edits appointments nor keeps the templates, unless
     * they manage a category: they start their appointments from a template too, and writing one stays with
     * the keepers of the templates.
     */
    private void requireMayReadTemplates(StationSession session) {
        if (session.hasPermission(StationPermission.EVENT_EDIT)) return;
        if (session.hasPermission(StationPermission.EVENT_MANAGE_TEMPLATE)) return;
        authority.requireCreatesEvents(session);
    }

    /** What the template hands its appointments, as the editor and the appointment both read it. */
    private TemplateRestrictions restrictionsOf(int templateId) {
        return new TemplateRestrictions(
                RestrictionAudience.of(restrictionService.findRestrictions(templateId)),
                RestrictionAudience.of(restrictionService.findViewRestrictions(templateId)));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}/registration-fields",
            methods = HttpMethod.PUT,
            summary = "Replace the registration questions an event template carries",
            tags = {"Event Templates"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetRegistrationFieldsRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegistrationTemplateField[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setRegistrationFields(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        var req = ctx.bodyAsClass(SetRegistrationFieldsRequest.class);
        var fields = req.fields() == null ? List.<RegistrationFieldDefinition>of() : req.fields();
        eventTemplateService.replaceRegistrationFields(
                id, fields.stream().map(RegistrationFieldDefinition::toDraft).toList());
        ctx.json(eventTemplateService.findRegistrationFields(id));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}",
            methods = HttpMethod.PUT,
            summary = "Update an event template",
            tags = {"Event Templates"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = UpdateTemplateRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventTemplate.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void update(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        var req = ctx.bodyAsClass(UpdateTemplateRequest.class);
        if (!eventTemplateService.update(id, req.toSettings())) {
            throw EventRefusal.EVENT_TEMPLATE_NOT_CHANGED.raise();
        }
        ctx.json(eventTemplateService
                .findById(id)
                .orElseThrow(EventRefusal.EVENT_TEMPLATE_NOT_HERE_AFTER_CHANGE::raise));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}",
            methods = HttpMethod.DELETE,
            summary = "Delete an event template",
            tags = {"Event Templates"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void delete(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        if (eventTemplateService.delete(id)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw EventRefusal.EVENT_TEMPLATE_NOT_DELETED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}/fields",
            methods = HttpMethod.PUT,
            summary = "Replace all fields for an event template",
            tags = {"Event Templates"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetFieldsRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AppointmentTemplateField[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setFields(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        var req = ctx.bodyAsClass(SetFieldsRequest.class);
        eventTemplateService.replaceFields(
                id, req.fields().stream().map(EventTemplateFieldData::toDraft).toList());
        ctx.json(eventTemplateService.findFields(id));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}/restrictions",
            methods = HttpMethod.PUT,
            summary = "Set who the appointments written from an event template are for",
            tags = {"Event Templates"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TemplateRestrictions.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = TemplateRestrictions.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setRestrictions(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        var req = ctx.bodyAsClass(TemplateRestrictions.class);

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

        ctx.json(restrictionsOf(id));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}/reminders",
            methods = HttpMethod.GET,
            summary = "List the days before an appointment its reminders go out, as the template sets them",
            tags = {"Event Templates"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Integer[].class)))
    private void getReminders(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        requireMayReadTemplates(StationSession.from(ctx));
        ctx.json(eventTemplateService.findReminderDays(id));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}/reminders",
            methods = HttpMethod.PUT,
            summary = "Replace the reminder days an event template hands over",
            tags = {"Event Templates"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventRoutes.SetRemindersRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Integer[].class)))
    private void setReminders(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, eventTemplateService::findById, EventTemplate::stationId);
        var req = ctx.bodyAsClass(EventRoutes.SetRemindersRequest.class);
        eventTemplateService.setReminders(id, req.daysBefore() != null ? req.daysBefore() : List.of());
        ctx.json(eventTemplateService.findReminderDays(id));
    }

    public record CreateTemplateRequest(String name) {}

    /**
     * A template's settings as the editor sends them.
     *
     * @param registrationDeadline            when sign-up closes, counted from each date's start, or null for none
     *                                        for no deadline
     * @param queueOrder                      how the waiting lists of appointments made from it are
     *                                        ordered, or null for by time
     */
    public record UpdateTemplateRequest(
            String name,
            @Nullable String title,
            @Nullable String description,
            @Nullable Integer categoryId,
            StationEvent.@Nullable EventType eventType,
            @Nullable Boolean requiresRegistration,
            @Nullable RegistrationDeadline registrationDeadline,
            @Nullable Boolean requiresConfirmation,
            @Nullable RestrictionMode restrictionMode,
            @Nullable Integer attendanceTemplateId,
            @Nullable Integer registrationLimit,
            @Nullable Integer minRegistrations,
            @Nullable Integer thresholdDays,
            @Nullable QueueOrder queueOrder) {

        EventTemplateSettings toSettings() {
            return new EventTemplateSettings(
                    name,
                    title,
                    description,
                    categoryId,
                    eventType,
                    requiresRegistration,
                    Objects.requireNonNullElse(registrationDeadline, RegistrationDeadline.none()),
                    requiresConfirmation,
                    restrictionMode,
                    attendanceTemplateId,
                    registrationLimit,
                    minRegistrations,
                    thresholdDays,
                    queueOrder);
        }
    }

    public record TemplateDetailResponse(
            EventTemplate template,
            List<AppointmentTemplateField> fields,
            TemplateRestrictions restriction,
            List<Integer> reminderDays,
            List<RegistrationTemplateField> registrationFields) {}

    /**
     * Both audiences a template hands to the appointments written from it.
     *
     * <p>The same pair an appointment carries, because applying the template hands exactly this over
     * to the appointment being written.
     *
     * @param register who those appointments are for
     * @param view     who may know those appointments exist
     */
    public record TemplateRestrictions(RestrictionAudience register, RestrictionAudience view) {}

    public record SetFieldsRequest(List<EventTemplateFieldData> fields) {}

    public record SetRegistrationFieldsRequest(List<RegistrationFieldDefinition> fields) {}
}
