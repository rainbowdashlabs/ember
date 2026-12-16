/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.FieldValueEntry;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldAssignment;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.PronounLanguage;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.FieldDependencies;
import dev.chojo.ember.feature.members.service.ProfileFieldService;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.question.FieldType;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * Routes for profile field definition management including CRUD operations,
 * field ordering, member value retrieval, and profile completeness checks.
 */
@Singleton
public class ProfileFieldRoutes implements Routes {

    private final ProfileFieldService profileFieldService;
    private final StationMemberService memberService;
    private final FieldAccess fieldAccess;

    @Inject
    public ProfileFieldRoutes(
            ProfileFieldService profileFieldService, StationMemberService memberService, FieldAccess fieldAccess) {
        this.profileFieldService = profileFieldService;
        this.memberService = memberService;
        this.fieldAccess = fieldAccess;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /**
     * Whether a new field lacks the name it needs. A spacer may arrive without one: it is a gap, and
     * the service numbers it instead.
     */
    private static boolean isUnnamedNonSpacer(ProfileFieldRequest request) {
        return isBlank(request.name()) && request.fieldType() != FieldType.SPACER;
    }

    /**
     * Loads a profile field definition and asserts it belongs to the caller's station.
     * Answers with 404 (rather than 403) when the field is absent or owned by another
     * station, so foreign field ids cannot be probed for existence.
     */
    private ProfileField requireOwnedField(Context ctx, int fieldId) {
        StationSession.from(ctx);
        return requireOwnedOrNotFound(ctx, fieldId, profileFieldService::findById, ProfileField::stationId);
    }

    /**
     * Loads a station member and asserts they belong to the caller's station.
     * Answers with 404 when the member is absent or owned by another station.
     */
    private StationMember requireOwnedMember(Context ctx, int memberId) {
        StationSession.from(ctx);
        return requireOwnedOrNotFound(ctx, memberId, memberService::findById, StationMember::stationId);
    }

    /**
     * How far the caller reaches into a member's answers, refusing one who reads none of them: neither that
     * member, nor their guardian, nor allowed to read the station's members, nor in a group looking after a
     * field asked of them.
     */
    private FieldAccess.ProfileReach requireMayRead(StationSession session, int memberId) {
        var reach = fieldAccess.reachOf(session, memberId);
        if (!reach.mayRead()) throw MemberRefusal.PROFILE_NOT_YOURS_TO_READ.raise();
        return reach;
    }

    /**
     * How far the caller reaches into a member's answers, refusing one who writes none of them: neither that
     * member, nor their guardian, nor allowed to edit the station's members, nor in a group looking after a
     * field asked of them with writing.
     */
    private FieldAccess.ProfileReach requireMayWrite(StationSession session, int memberId) {
        var reach = fieldAccess.reachOf(session, memberId);
        if (!reach.mayWrite()) throw MemberRefusal.PROFILE_NOT_YOURS_TO_WRITE.raise();
        return reach;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/profile-fields", this::list, StationPermission.USER);
        routes.get(prefix + "/pronoun-presets", this::pronounPresets, StationPermission.LOGIN);
        routes.post(prefix + "/profile-fields", this::create, StationPermission.MEMBER_FIELDS);
        routes.put(prefix + "/profile-fields/order", this::reorder, StationPermission.MEMBER_FIELDS);
        routes.get(prefix + "/profile-fields/assignments", this::listAssignments, StationPermission.USER);
        routes.get(prefix + "/profile-fields/{id}", this::get, StationPermission.USER);
        routes.put(prefix + "/profile-fields/{id}", this::update, StationPermission.MEMBER_FIELDS);
        routes.delete(prefix + "/profile-fields/{id}", this::delete, StationPermission.MEMBER_FIELDS);

        routes.put(prefix + "/profile-fields/{id}/assignments", this::assign, StationPermission.MEMBER_FIELDS);
        routes.delete(prefix + "/profile-fields/{id}/assignments", this::unassign, StationPermission.MEMBER_FIELDS);

        routes.get(prefix + "/station-members/{memberId}/fields", this::getApplicableFields, StationPermission.USER);
        routes.get(prefix + "/station-members/{memberId}/profile", this::getValues, StationPermission.USER);
        routes.put(prefix + "/station-members/{memberId}/profile", this::setValues, StationPermission.USER);
    }

    @OpenApi(
            path = "/api/v1/profile-fields",
            methods = HttpMethod.GET,
            summary = "List profile field definitions for the current station",
            tags = {"Profile Fields"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProfileField[].class)))
    private void list(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(profileFieldService.findByStation(session.stationId()));
    }

    @OpenApi(
            path = "/api/v1/pronoun-presets",
            methods = HttpMethod.GET,
            summary = "The languages a gender field gives pronouns in, with the roles each tells apart and the two"
                    + " predefined answers",
            tags = {"Profile Fields"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PronounLanguage[].class)))
    private void pronounPresets(Context ctx) {
        ctx.json(PronounLanguage.all());
    }

    @OpenApi(
            path = "/api/v1/profile-fields",
            methods = HttpMethod.POST,
            summary = "Create a profile field definition",
            tags = {"Profile Fields"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProfileFieldRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = ProfileField.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void create(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ProfileFieldRequest.class);
        if (request.fieldType() == null || isUnnamedNonSpacer(request)) {
            throw MemberRefusal.PROFILE_FIELD_DETAILS_MISSING_ON_CREATE.raise();
        }
        profileFieldService.requireDependencyAllowed(
                session.stationId(), 0, request.shownIfFieldId(), request.fieldSetId());
        profileFieldService.requireSetAllowed(session.stationId(), request.fieldSetId());
        ProfileField created = profileFieldService.create(
                session.stationId(),
                request.name(),
                request.fieldType(),
                configOf(request),
                request.required() != null && request.required(),
                request.readonly() != null && request.readonly(),
                request.width(),
                Boolean.TRUE.equals(request.keepOnArchive()));
        profileFieldService.dependOn(created.id(), request.shownIfFieldId(), request.fieldSetId());
        profileFieldService.joinSet(created.id(), request.fieldSetId());
        ctx.status(HttpStatus.CREATED)
                .json(profileFieldService.findById(created.id()).orElse(created));
    }

    @OpenApi(
            path = "/api/v1/profile-fields/assignments",
            methods = HttpMethod.GET,
            summary = "Who each of this station's fields is asked of",
            tags = {"Profile Fields"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProfileFieldAssignment[].class)))
    private void listAssignments(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(profileFieldService.findAssignmentsByStation(session.stationId()));
    }

    @OpenApi(
            path = "/api/v1/profile-fields/{id}/assignments",
            methods = HttpMethod.PUT,
            summary = "Ask a kind of member, or a group, this question",
            description = "Adds the assignment or updates how the question is put to that audience.",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AssignmentRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void assign(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedField(ctx, id);
        var request = ctx.bodyAsClass(AssignmentRequest.class);
        var role = request.role();
        var groupId = request.groupId();
        if ((role == null) == (groupId == null)) {
            throw MemberRefusal.PROFILE_FIELD_AUDIENCE_AMBIGUOUS_ON_ASSIGN.raise();
        }
        if (role != null) {
            profileFieldService.assignToRole(
                    id,
                    role,
                    request.position(),
                    request.widthOverride(),
                    request.readonlyOverride(),
                    request.requiredOverride(),
                    request.suggestableOverride());
        } else {
            profileFieldService.assignToGroup(
                    id,
                    groupId,
                    request.position(),
                    request.widthOverride(),
                    request.readonlyOverride(),
                    request.requiredOverride(),
                    request.suggestableOverride());
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/profile-fields/{id}/assignments",
            methods = HttpMethod.DELETE,
            summary = "Stop asking a kind of member, or a group, this question",
            description = "The definition stays; only this audience stops being asked.",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AssignmentRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void unassign(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedField(ctx, id);
        var request = ctx.bodyAsClass(AssignmentRequest.class);
        var role = request.role();
        var groupId = request.groupId();
        if ((role == null) == (groupId == null)) {
            throw MemberRefusal.PROFILE_FIELD_AUDIENCE_AMBIGUOUS_ON_UNASSIGN.raise();
        }
        if (role != null) {
            profileFieldService.unassignRole(id, role);
        } else {
            profileFieldService.unassignGroup(id, groupId);
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/profile-fields/{id}",
            methods = HttpMethod.GET,
            summary = "Get a profile field definition",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProfileField.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void get(Context ctx) {
        int id = pathInt(ctx, "id");
        ctx.json(requireOwnedField(ctx, id));
    }

    @OpenApi(
            path = "/api/v1/profile-fields/{id}",
            methods = HttpMethod.PUT,
            summary = "Update a profile field definition",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "unlinkDependents", type = Boolean.class),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProfileFieldRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProfileField.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void update(Context ctx) {
        int id = pathInt(ctx, "id");
        var request = ctx.bodyAsClass(ProfileFieldRequest.class);
        if (isBlank(request.name()) || request.fieldType() == null) {
            throw MemberRefusal.PROFILE_FIELD_DETAILS_MISSING_ON_CHANGE.raise();
        }
        requireOwnedField(ctx, id);
        int stationId = StationSession.from(ctx).stationId();
        profileFieldService.requireSetAllowed(stationId, request.fieldSetId());
        var change = changeOf(request);
        if (unlinksDependents(ctx) && !FieldDependencies.canBeCondition(change.fieldType())) {
            var changed = profileFieldService.changeUnlinkingDependents(stationId, id, change);
            ctx.json(profileFieldService.findById(id).orElse(changed));
            return;
        }
        profileFieldService.requireDependencyAllowed(stationId, id, change.shownIfFieldId(), change.fieldSetId());
        var changed = profileFieldService.change(id, change);
        ctx.json(profileFieldService.findById(id).orElse(changed));
    }

    /** Everything a change of a question asks for, with the flags a request may leave out read as off. */
    private static ProfileFieldService.FieldChange changeOf(ProfileFieldRequest request) {
        return new ProfileFieldService.FieldChange(
                request.name(),
                request.fieldType(),
                configOf(request),
                request.required() != null && request.required(),
                request.readonly() != null && request.readonly(),
                request.width(),
                request.keepOnArchive() != null && request.keepOnArchive(),
                request.shownIfFieldId(),
                request.fieldSetId());
    }

    /**
     * Whether the caller asked for the questions shown under this one to be shown unconditionally, so
     * that deleting it or changing its type is not refused because of them.
     */
    private static boolean unlinksDependents(Context ctx) {
        return "true".equals(ctx.queryParam("unlinkDependents"));
    }

    /**
     * Puts the fields in the given order, in one request rather than one per field.
     *
     * <p>Registered before the path that takes a field id, or "order" is read as one.
     */
    @OpenApi(
            path = "/api/v1/profile-fields/order",
            methods = HttpMethod.PUT,
            summary = "Put one audience's profile fields in order",
            tags = {"Profile Fields"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FieldOrderRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void reorder(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(FieldOrderRequest.class);
        if (req.role() == null) throw MemberRefusal.PROFILE_FIELD_ORDER_AUDIENCE_MISSING.raise();
        profileFieldService.reorder(
                session.stationId(), req.role(), req.fieldIds() != null ? req.fieldIds() : List.of());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/profile-fields/{id}",
            methods = HttpMethod.DELETE,
            summary = "Delete a profile field definition",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "unlinkDependents", type = Boolean.class),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void delete(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedField(ctx, id);
        int stationId = StationSession.from(ctx).stationId();
        boolean deleted = unlinksDependents(ctx)
                ? profileFieldService.deleteUnlinkingDependents(stationId, id)
                : profileFieldService.delete(id);
        if (!deleted) throw MemberRefusal.PROFILE_FIELD_NOT_HERE_ON_DELETE.raise();
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/station-members/{memberId}/fields",
            methods = HttpMethod.GET,
            summary = "Get applicable profile field definitions for a member based on their user type",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = ProfileFieldService.MergedField[].class)))
    private void getApplicableFields(Context ctx) {
        int memberId = pathInt(ctx, "memberId");
        requireOwnedMember(ctx, memberId);
        var reach = fieldAccess.reachOf(StationSession.from(ctx), memberId);
        ctx.json(fieldAccess.formAsSeenBy(reach, profileFieldService.findApplicableFields(memberId)));
    }

    @OpenApi(
            path = "/api/v1/station-members/{memberId}/profile",
            methods = HttpMethod.GET,
            summary = "Get profile field values for a member",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = ProfileFieldService.MergedValue[].class)))
    private void getValues(Context ctx) {
        int memberId = pathInt(ctx, "memberId");
        requireOwnedMember(ctx, memberId);
        var reach = requireMayRead(StationSession.from(ctx), memberId);
        ctx.json(fieldAccess.answersAsSeenBy(reach, profileFieldService.findValues(memberId)));
    }

    /**
     * Writes a member's field values.
     *
     * <p>Only the member, their guardian or somebody allowed to edit members writes them; editing
     * members also unlocks the fields that are read-only to everybody else.
     *
     * <p>Which answers are written is the service's to decide, for the station's questions and the
     * association's alike: only questions put to this member, and a locked one only by the member
     * management.
     */
    @OpenApi(
            path = "/api/v1/station-members/{memberId}/profile",
            methods = HttpMethod.PUT,
            summary = "Set profile field values for a member (batch upsert)",
            description = "Provide all field values to set. Each entry is upserted.",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetValuesRequest.class)),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = ProfileFieldService.MergedValue[].class)))
    private void setValues(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        requireOwnedMember(ctx, memberId);
        var reach = requireMayWrite(session, memberId);
        var request = ctx.bodyAsClass(SetValuesRequest.class);

        List<FieldValueEntry> entries = request.values() != null
                ? request.values().stream()
                        .map(v -> new FieldValueEntry(v.fieldId(), v.value(), originOf(v)))
                        .toList()
                : List.of();
        var saved = profileFieldService.setValues(
                memberId, entries, session.member().id(), fieldAccess.writerFor(session, reach));
        ctx.json(fieldAccess.answersAsSeenBy(reach, saved));
    }

    /** An entry that names no origin is the station's own, which is what every older caller sends. */
    private static FieldOrigin originOf(FieldValueEntry entry) {
        return entry.origin() != null ? entry.origin() : FieldOrigin.STATION;
    }

    /**
     * The settings a request names, or the empty ones where it names none.
     *
     * @throws RefusalResponse {@link MemberRefusal#FIELD_SUGGESTION_HINT_TOO_LONG} for a document hint longer
     *                         than a form shows
     */
    private static ProfileFieldConfig configOf(ProfileFieldRequest request) {
        var config = request.config() != null ? request.config() : ProfileFieldConfig.empty();
        var hint = config.suggestionDocumentHint();
        if (hint != null && hint.length() > ProfileFieldConfig.MAX_SUGGESTION_HINT_LENGTH) {
            throw MemberRefusal.FIELD_SUGGESTION_HINT_TOO_LONG.raise();
        }
        return config;
    }

    /**
     * @param config the field's settings as an object, the same shape the field is read back in.
     *               It used to be JSON text on the way in and an object on the way out, and the two
     *               halves of that never agreed: a setting the record did not name was dropped
     *               without a word, which is how a field of group scope lost its group.
     * @param width  how much of a row the question takes by default, which an assignment may
     *               override, or {@code null} for the whole row
     * @param shownIfFieldId the yes/no, choice or text question of the station this one depends on, or {@code null} for none
     * @param fieldSetId     the station's group of fields this one belongs to, or {@code null} for none
     */
    public record ProfileFieldRequest(
            String name,
            FieldType fieldType,
            ProfileFieldConfig config,
            Boolean required,
            Boolean readonly,
            @Nullable String width,
            Boolean keepOnArchive,
            @Nullable Integer shownIfFieldId,
            @Nullable Integer fieldSetId) {}

    /**
     * Who a field is asked of, and how it is put to them.
     *
     * <p>Exactly one of {@code role} and {@code groupId} is given. Sending both, or neither, is the
     * caller failing to specify who is asked. An override left {@code null} takes the question's own
     * setting.
     */
    public record AssignmentRequest(
            @Nullable ProfileFieldScope role,
            @Nullable Integer groupId,
            int position,
            @Nullable String widthOverride,
            @Nullable Boolean readonlyOverride,
            @Nullable Boolean requiredOverride,
            @Nullable Boolean suggestableOverride) {}

    /** The fields of one audience in the order they should stand. */
    public record FieldOrderRequest(ProfileFieldScope role, List<Integer> fieldIds) {}

    public record SetValuesRequest(List<FieldValueEntry> values) {}
}
