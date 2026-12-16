/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.FieldAnswerSuggested;
import dev.chojo.ember.event.events.FieldSuggestionDecided;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.media.image.MediaTypes;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.FieldSuggestion;
import dev.chojo.ember.feature.members.entity.FieldSuggestionFile;
import dev.chojo.ember.feature.members.entity.FieldSuggestionOutcome;
import dev.chojo.ember.feature.members.entity.FieldSuggestionView;
import dev.chojo.ember.feature.members.entity.FieldValueEntry;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.repository.FieldSuggestionRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.ProfileFieldService.MergedField;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.entity.StorageScope;
import dev.chojo.ember.feature.storage.entity.Variant;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.util.sql.Transactions;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * New answers to read-only profile fields, suggested by a member or whoever looks after them, and decided by
 * somebody who writes that field for that member.
 *
 * <p>A suggestion is made by the member themselves or a guardian acting for them, for a station field that
 * is read-only on the member's form and takes suggestions there. Its value is checked the way an answer is
 * checked, so a suggestion that could never be written is refused at once rather than at its approval.
 *
 * <p>An empty suggestion is a suggestion to clear the answer, for a licence class that lapsed or a card given
 * back, and is approved like any other.
 *
 * <p>Whoever writes the field for the member decides: a holder of {@link StationPermission#MEMBER_EDIT}, or a
 * member of a group that looks after the field with writing, for a member the field is asked of. Nobody
 * decides a suggestion they made or one about their own answer, and to anybody else an open suggestion looks
 * the same as none. Approving writes the value through the same path as an edit by the decider, so the change
 * history shows the decider and the group rules are checked against the decider's permissions; a value the
 * decider cannot write any more, because the field is no longer asked of the member, keeps the suggestion
 * open.
 *
 * <p>A suggestion may carry one document. It is kept in the station's storage while the suggestion is open,
 * filed among the member's documents once it is approved where the station keeps documents, and deleted
 * otherwise. A newer suggestion for the same answer closes the open one as replaced, document and all; the
 * people deciding are told of the first one only, since a correction asks them nothing new.
 */
@Singleton
public class FieldSuggestionService {
    /** The longest note or denial reason, which is what a notification and a list row still show in full. */
    public static final int MAX_TEXT_LENGTH = 500;

    private static final Logger log = getLogger(FieldSuggestionService.class);
    private static final StorageCategory CATEGORY = StorageCategory.FIELD_SUGGESTION_DOCUMENTS;
    private static final DocumentIntake.Refusals DOCUMENT_REFUSALS = new DocumentIntake.Refusals(
            MemberRefusal.FIELD_SUGGESTION_NEEDS_DOCUMENT,
            DocumentRefusal.DOCUMENT_UPLOAD_TOO_LARGE,
            MemberRefusal.FIELD_SUGGESTION_FILE_UNREADABLE,
            DocumentRefusal.DOCUMENT_UPLOAD_NO_ROOM,
            DocumentRefusal.DOCUMENT_UPLOAD_NOT_WHAT_IT_IS_CALLED);

    private final FieldSuggestionRepository suggestions;
    private final StationMemberRepository members;
    private final ProfileFieldService profileFields;
    private final FieldAccess fieldAccess;
    private final GuardianPolicy guardians;
    private final DocumentIntake intake;
    private final StorageService storage;
    private final DocumentService documents;
    private final ModuleAvailability modules;
    private final DomainEventBus eventBus;
    private final MemberIdentityFactory identities;

    @Inject
    public FieldSuggestionService(
            FieldSuggestionRepository suggestions,
            StationMemberRepository members,
            ProfileFieldService profileFields,
            FieldAccess fieldAccess,
            GuardianPolicy guardians,
            DocumentIntake intake,
            StorageService storage,
            DocumentService documents,
            ModuleAvailability modules,
            DomainEventBus eventBus,
            MemberIdentityFactory identities) {
        this.suggestions = suggestions;
        this.members = members;
        this.profileFields = profileFields;
        this.fieldAccess = fieldAccess;
        this.guardians = guardians;
        this.intake = intake;
        this.storage = storage;
        this.documents = documents;
        this.modules = modules;
        this.eventBus = eventBus;
        this.identities = identities;
    }

    /**
     * Suggests a new answer, replacing the open suggestion for the same answer.
     *
     * @param session  the member suggesting, for themselves or a member in their care
     * @param memberId the member whose answer it is, already known to be of the session's station
     * @param fieldId  the station field
     * @param value    the answer as the profile form sends one
     * @param note     a note for the people deciding, or null
     * @param file     the document handed in with it, or null
     * @return the open suggestion
     * @throws dev.chojo.ember.api.refusal.RefusalResponse where the suggester does not act for the member, the
     *                                                     field takes no suggestions from them, the value or note
     *                                                     is not accepted, or a required document is missing
     */
    public FieldSuggestion suggest(
            StationSession session,
            int memberId,
            int fieldId,
            String value,
            @Nullable String note,
            @Nullable UploadedFile file) {
        requireActsFor(session, memberId);
        var field = suggestableField(memberId, fieldId);
        String kept = blankToNull(note);
        if (kept != null && kept.length() > MAX_TEXT_LENGTH) throw MemberRefusal.FIELD_SUGGESTION_NOTE_TOO_LONG.raise();
        ProfileAnswers.kept(
                field.fieldType(),
                field.config().settings(field.required()).asQuestion(field.name(), field.fieldType()),
                ProfileAnswers.said(value));
        var upload = file == null ? null : intake.admit(session.stationId(), CATEGORY, file, DOCUMENT_REFUSALS);
        if (upload == null && field.config().suggestionNeedsDocument()) {
            throw MemberRefusal.FIELD_SUGGESTION_NEEDS_DOCUMENT.raise();
        }
        var scope = scopeOf(session);
        var created = Transactions.call(() -> {
            suggestions.lockAnswersOf(memberId);
            var replaced = suggestions.closeOpen(fieldId, memberId);
            replaced.ifPresent(id -> dropFile(scope, id));
            var suggestion = suggestions.suggest(
                    fieldId, memberId, value, kept, session.member().id());
            if (upload != null) {
                suggestions.putFile(suggestion.id(), upload.fileName(), mimeTypeOf(upload), upload.data().length);
                storage.store(scope, CATEGORY, contentKey(suggestion.id()), upload.data(), mimeTypeOf(upload));
            }
            if (replaced.isEmpty()) {
                Transactions.afterCommit(() -> eventBus.publish(new FieldAnswerSuggested(
                        session.stationId(), memberId, fieldId, session.member().id())));
            }
            return suggestion;
        });
        log.info(
                "Answer suggested: member={}, field={}, suggestion={}, by={}",
                memberId,
                fieldId,
                created.id(),
                session.member().id());
        return created;
    }

    /**
     * Takes back the open suggestion for one answer.
     *
     * @param session  the member taking it back, for themselves or a member in their care
     * @param memberId the member whose answer it is, already known to be of the session's station
     * @param fieldId  the station field
     */
    public void withdraw(StationSession session, int memberId, int fieldId) {
        requireActsFor(session, memberId);
        var open =
                suggestions.findOpen(fieldId, memberId).orElseThrow(MemberRefusal.FIELD_SUGGESTION_NONE_WAITING::raise);
        var scope = scopeOf(session);
        Transactions.run(() -> {
            if (!suggestions.decide(open.id(), FieldSuggestionOutcome.WITHDRAWN, null, null)) {
                throw MemberRefusal.FIELD_SUGGESTION_NONE_WAITING.raise();
            }
            dropFile(scope, open.id());
        });
    }

    /**
     * The open suggestions for a member's answers, as the member and whoever acts for them see them.
     *
     * @param memberId the member
     * @return the open suggestions of the member, oldest first
     */
    public List<FieldSuggestion> openOf(int memberId) {
        return suggestions.findOpenOfMember(memberId);
    }

    /**
     * An open suggestion by its id, wherever it is; whether the reader reaches it is decided by every method
     * taking a session.
     *
     * @param suggestionId the suggestion
     * @return the suggestion, or empty where none is open under that id
     */
    public Optional<FieldSuggestion> findOpen(int suggestionId) {
        return suggestions.findOpenById(suggestionId);
    }

    /**
     * The open suggestions at the session's station the reader may decide, oldest first.
     *
     * @param session the reader
     * @return the suggestions
     */
    public List<FieldSuggestion> decidableBy(StationSession session) {
        boolean editsAll = session.hasPermission(StationPermission.MEMBER_EDIT);
        var reader = FieldReader.onMemberScreens(session);
        var cared = editsAll ? Set.<Integer>of() : fieldAccess.caredFieldIds(reader, true);
        if (!editsAll && cared.isEmpty()) return List.of();
        int self = session.member().id();
        var others = suggestions.findOpenAtStation(session.stationId()).stream()
                .filter(suggestion -> !isOwn(suggestion, self))
                .toList();
        if (editsAll || others.isEmpty()) return others;
        var caredOfMember = new HashMap<Integer, Set<Integer>>();
        return others.stream()
                .filter(suggestion -> cared.contains(suggestion.fieldId()))
                .filter(suggestion -> caredOfMember
                        .computeIfAbsent(
                                suggestion.memberId(),
                                memberId -> fieldAccess.caredFieldIdsAskedOf(reader, memberId, true))
                        .contains(suggestion.fieldId()))
                .toList();
    }

    /**
     * The open suggestions the reader may decide, as the list of open decisions shows them.
     *
     * @param session the reader
     * @return the suggestions, oldest first
     */
    public List<FieldSuggestionView> decidableViews(StationSession session) {
        return viewsOf(decidableBy(session), suggestion -> true);
    }

    /**
     * The open suggestions for one member's answers that the reader reaches: every one for the member and whoever
     * acts for them, the ones they decide for anybody else.
     *
     * @param session  the reader
     * @param memberId the member, already known to be of the session's station
     * @return the suggestions, oldest first
     */
    public List<FieldSuggestionView> openViewsOf(StationSession session, int memberId) {
        var open = suggestions.findOpenOfMember(memberId);
        if (open.isEmpty()) return List.of();
        Predicate<FieldSuggestion> decides = decidesForOneMember(session, memberId);
        if (!guardians.mayActFor(session.user(), memberId)) {
            open = open.stream().filter(decides).toList();
        }
        return viewsOf(open, decides);
    }

    /**
     * Whether the reader decides a suggestion about one member, with what that takes worked out once rather than
     * per suggestion.
     */
    private Predicate<FieldSuggestion> decidesForOneMember(StationSession session, int memberId) {
        int self = session.member().id();
        if (session.hasPermission(StationPermission.MEMBER_EDIT)) return suggestion -> !isOwn(suggestion, self);
        var cared = fieldAccess.caredFieldIdsAskedOf(FieldReader.onMemberScreens(session), memberId, true);
        return suggestion -> !isOwn(suggestion, self) && cared.contains(suggestion.fieldId());
    }

    private List<FieldSuggestionView> viewsOf(List<FieldSuggestion> open, Predicate<FieldSuggestion> decides) {
        if (open.isEmpty()) return List.of();
        var files = suggestions.findFiles(open.stream().map(FieldSuggestion::id).toList());
        var answers = new HashMap<Integer, Map<Integer, String>>();
        var fieldsById = new HashMap<Integer, Optional<ProfileField>>();
        var people = new HashMap<Integer, MemberIdentity>();
        var views = new ArrayList<FieldSuggestionView>();
        for (FieldSuggestion suggestion : open) {
            var field = fieldsById.computeIfAbsent(suggestion.fieldId(), profileFields::findById);
            if (field.isEmpty()) continue;
            var current = answers.computeIfAbsent(suggestion.memberId(), this::stationAnswersOf);
            var file = Optional.ofNullable(files.get(suggestion.id()));
            Integer suggestedBy = suggestion.suggestedBy();
            views.add(new FieldSuggestionView(
                    suggestion.id(),
                    people.computeIfAbsent(suggestion.memberId(), identities::fromMemberId),
                    suggestion.fieldId(),
                    field.get().name(),
                    field.get().fieldType(),
                    current.get(suggestion.fieldId()),
                    suggestion.value(),
                    suggestion.note(),
                    suggestion.suggestedAt(),
                    suggestedBy == null ? null : people.computeIfAbsent(suggestedBy, identities::fromMemberId),
                    file.map(FieldSuggestionFile::fileName).orElse(null),
                    file.map(FieldSuggestionFile::mimeType).orElse(null),
                    decides.test(suggestion)));
        }
        return views;
    }

    private Map<Integer, String> stationAnswersOf(int memberId) {
        var answers = new HashMap<Integer, String>();
        for (var value : profileFields.findValues(memberId)) {
            if (value.origin() == FieldOrigin.STATION && value.value() != null)
                answers.put(value.fieldId(), value.value());
        }
        return answers;
    }

    /**
     * Whether somebody decides a suggestion: they write the field for that member, and it is neither theirs
     * nor about their own answer.
     *
     * @param session   the reader
     * @param suggestion the suggestion
     * @return whether they may approve or deny it
     */
    public boolean mayDecide(StationSession session, FieldSuggestion suggestion) {
        if (isOwn(suggestion, session.member().id())) return false;
        if (session.hasPermission(StationPermission.MEMBER_EDIT)) return true;
        return fieldAccess
                .caredFieldIdsAskedOf(FieldReader.onMemberScreens(session), suggestion.memberId(), true)
                .contains(suggestion.fieldId());
    }

    /**
     * Approves a suggestion: the answer takes the suggested value, written as the decider, and its document is
     * filed among the member's documents where the station keeps them.
     *
     * @param session      the decider
     * @param suggestionId the suggestion
     */
    public void approve(StationSession session, int suggestionId) {
        var suggestion = requireDecidable(session, suggestionId);
        var writer = deciderAsWriter(session, suggestion.memberId());
        Transactions.run(() -> {
            requireWritable(suggestion, writer);
            if (!suggestions.decide(
                    suggestionId,
                    FieldSuggestionOutcome.APPROVED,
                    session.member().id(),
                    null)) {
                throw MemberRefusal.FIELD_SUGGESTION_NOT_OPEN.raise();
            }
            profileFields.setValues(
                    suggestion.memberId(),
                    List.of(new FieldValueEntry(suggestion.fieldId(), suggestion.value(), FieldOrigin.STATION)),
                    session.member().id(),
                    writer);
            Transactions.afterCommit(() -> eventBus.publish(decided(session, suggestion, true, null)));
        });
        suggestions.findFile(suggestionId).ifPresent(file -> fileWithTheMember(session, suggestion, file));
        log.info(
                "Suggestion approved: suggestion={}, by={}",
                suggestionId,
                session.member().id());
    }

    /**
     * Denies a suggestion: the answer stays as it was and the document is deleted.
     *
     * @param session      the decider
     * @param suggestionId the suggestion
     * @param reason       why, or null or blank for no reason
     */
    public void deny(StationSession session, int suggestionId, @Nullable String reason) {
        String given = blankToNull(reason);
        if (given != null && given.length() > MAX_TEXT_LENGTH) {
            throw MemberRefusal.FIELD_SUGGESTION_REASON_TOO_LONG.raise();
        }
        var suggestion = requireDecidable(session, suggestionId);
        var scope = scopeOf(session);
        Transactions.run(() -> {
            if (!suggestions.decide(
                    suggestionId,
                    FieldSuggestionOutcome.DENIED,
                    session.member().id(),
                    given)) {
                throw MemberRefusal.FIELD_SUGGESTION_NOT_OPEN.raise();
            }
            dropFile(scope, suggestionId);
            Transactions.afterCommit(() -> eventBus.publish(decided(session, suggestion, false, given)));
        });
        log.info(
                "Suggestion denied: suggestion={}, by={}",
                suggestionId,
                session.member().id());
    }

    /**
     * The document of an open suggestion, for whoever suggested it, acts for the member, or decides it.
     *
     * @param session      the reader
     * @param suggestionId the suggestion
     * @return the document and its bytes, or empty where it has none or they are gone
     */
    public Optional<SuggestionDocument> documentOf(StationSession session, int suggestionId) {
        var suggestion = requireOpenAt(session.stationId(), suggestionId);
        if (!guardians.mayActFor(session.user(), suggestion.memberId()) && !mayDecide(session, suggestion)) {
            throw MemberRefusal.FIELD_SUGGESTION_NOT_OPEN.raise();
        }
        return suggestions.findFile(suggestionId).flatMap(file -> storage.readAllBytes(
                        scopeOf(session), CATEGORY, contentKey(suggestionId), Variant.ORIGINAL)
                .map(bytes -> new SuggestionDocument(file, bytes)));
    }

    /**
     * A suggestion's document with its bytes.
     *
     * @param file  what is known about the document
     * @param bytes its content
     */
    public record SuggestionDocument(FieldSuggestionFile file, byte[] bytes) {}

    /**
     * Files an approved suggestion's document among the member's documents where the station keeps them, and
     * drops it from the suggestion either way. The approval stands whatever happens here: a document that could
     * not be filed is logged and dropped rather than kept where nobody can reach it.
     */
    private void fileWithTheMember(StationSession session, FieldSuggestion suggestion, FieldSuggestionFile file) {
        var scope = scopeOf(session);
        try {
            fileIfKept(session, scope, suggestion, file);
        } catch (RuntimeException e) {
            log.warn("Document of approved suggestion {} could not be filed and is dropped", suggestion.id(), e);
        }
        Transactions.run(() -> dropFile(scope, suggestion.id()));
    }

    private void fileIfKept(
            StationSession session, StorageScope scope, FieldSuggestion suggestion, FieldSuggestionFile file) {
        if (modules.isOn(session.stationId(), StationModule.DOCUMENTS)) {
            var title = profileFields
                    .findById(suggestion.fieldId())
                    .map(field -> field.name())
                    .orElse(file.fileName());
            Integer suggestedBy = suggestion.suggestedBy();
            storage.readAllBytes(scope, CATEGORY, contentKey(suggestion.id()), Variant.ORIGINAL)
                    .ifPresent(bytes -> documents.store(
                            session.stationId(),
                            List.of(suggestion.memberId()),
                            title,
                            file.fileName(),
                            file.mimeType(),
                            bytes,
                            false,
                            false,
                            suggestedBy == null ? Uploader.nobody() : Uploader.member(suggestedBy),
                            List.of()));
        }
    }

    /**
     * The decider as the writer of the approved value: the member management where they edit the register,
     * otherwise a caretaker of the fields their groups look after for that member. Never as somebody acting for
     * the member, who does not pass the field's lock and is not why they decide.
     */
    private ProfileWriter deciderAsWriter(StationSession session, int memberId) {
        var held = session.user().permissions();
        if (session.hasPermission(StationPermission.MEMBER_EDIT)) return ProfileWriter.station(true, held);
        return ProfileWriter.caretaker(
                fieldAccess.caredFieldIdsAskedOf(FieldReader.onMemberScreens(session), memberId, true), held);
    }

    private void requireWritable(FieldSuggestion suggestion, ProfileWriter writer) {
        boolean writable = profileFields.findApplicableFields(suggestion.memberId()).stream()
                .anyMatch(field -> field.origin() == FieldOrigin.STATION
                        && field.id() == suggestion.fieldId()
                        && ProfileAnswers.writable(field, writer));
        if (!writable) throw MemberRefusal.FIELD_SUGGESTION_CANNOT_BE_WRITTEN.raise();
    }

    private static FieldSuggestionDecided decided(
            StationSession session, FieldSuggestion suggestion, boolean approved, @Nullable String reason) {
        return new FieldSuggestionDecided(
                session.stationId(),
                suggestion.memberId(),
                suggestion.fieldId(),
                suggestion.suggestedBy(),
                approved,
                reason);
    }

    private static boolean isOwn(FieldSuggestion suggestion, int self) {
        Integer suggestedBy = suggestion.suggestedBy();
        return suggestion.memberId() == self || (suggestedBy != null && suggestedBy == self);
    }

    private void dropFile(StorageScope scope, int suggestionId) {
        if (!suggestions.deleteFile(suggestionId)) return;
        Transactions.afterCommit(() -> storage.delete(scope, CATEGORY, contentKey(suggestionId)));
    }

    private FieldSuggestion requireDecidable(StationSession session, int suggestionId) {
        var suggestion = requireOpenAt(session.stationId(), suggestionId);
        if (!mayDecide(session, suggestion)) throw MemberRefusal.FIELD_SUGGESTION_NOT_OPEN.raise();
        return suggestion;
    }

    private FieldSuggestion requireOpenAt(int stationId, int suggestionId) {
        return suggestions
                .findOpenById(suggestionId)
                .filter(suggestion -> members.findById(suggestion.memberId())
                        .filter(member -> member.stationId() == stationId && !member.former())
                        .isPresent())
                .orElseThrow(MemberRefusal.FIELD_SUGGESTION_NOT_OPEN::raise);
    }

    private void requireActsFor(StationSession session, int memberId) {
        if (!guardians.mayActFor(session.user(), memberId)) throw MemberRefusal.FIELD_SUGGESTION_NOT_YOURS.raise();
    }

    private MergedField suggestableField(int memberId, int fieldId) {
        return profileFields.findApplicableFields(memberId).stream()
                .filter(field -> field.origin() == FieldOrigin.STATION && field.id() == fieldId)
                .filter(MergedField::suggestable)
                .findFirst()
                .orElseThrow(MemberRefusal.FIELD_SUGGESTION_NOT_OFFERED::raise);
    }

    private static StorageScope scopeOf(StationSession session) {
        return new StorageScope.Station(session.stationId(), session.stationUid());
    }

    private static String mimeTypeOf(DocumentIntake.Upload upload) {
        return Objects.requireNonNullElse(upload.declaredType(), MediaTypes.UNTYPED);
    }

    private static String contentKey(int suggestionId) {
        return suggestionId + "/file";
    }

    private static @Nullable String blankToNull(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
