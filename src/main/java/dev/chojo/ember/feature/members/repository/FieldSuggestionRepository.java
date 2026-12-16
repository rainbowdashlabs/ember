/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.members.entity.FieldSuggestion;
import dev.chojo.ember.feature.members.entity.FieldSuggestionFile;
import dev.chojo.ember.feature.members.entity.FieldSuggestionOutcome;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * The answers members suggested for read-only profile fields, the documents handed in with them, and the
 * decisions on them.
 *
 * <p>A member has at most one open suggestion per field; suggesting again closes the open one as replaced and
 * starts a new one, so a decision always concerns the value the decider saw. A suggestion is decided once:
 * whoever decides first wins, and a second decision finds nothing open.
 */
@Singleton
public class FieldSuggestionRepository {

    /**
     * Stores a suggested answer. Where one is still open for the same field and member, it has to be closed
     * first, see {@link #closeOpen(int, int)}.
     *
     * @param fieldId     the field
     * @param memberId    the member whose answer it is
     * @param value       the suggested answer
     * @param note        the suggester's note, or null
     * @param suggestedBy the member suggesting it
     * @return the open suggestion
     */
    public FieldSuggestion suggest(int fieldId, int memberId, String value, @Nullable String note, int suggestedBy) {
        return query("""
                INSERT INTO profile_field_suggestion(field_id, member_id, value, note, suggested_by)
                VALUES (:field_id, :member_id, :value, :note, :suggested_by)
                RETURNING %s;""", FieldSuggestion.COLUMNS)
                .single(call().bind("field_id", fieldId)
                        .bind("member_id", memberId)
                        .bind("value", value)
                        .bind("note", note)
                        .bind("suggested_by", suggestedBy))
                .map(FieldSuggestion.map())
                .first()
                .orElseThrow();
    }

    /**
     * Closes the open suggestion for one member's answer to one field as replaced, so a decision on it finds
     * nothing open and nobody approves a value they did not see.
     *
     * @param fieldId  the field
     * @param memberId the member
     * @return the id of the suggestion closed, or empty where none was open
     */
    public Optional<Integer> closeOpen(int fieldId, int memberId) {
        return query("""
                UPDATE profile_field_suggestion
                SET decided_at = now(), outcome = :outcome
                WHERE field_id = :field_id AND member_id = :member_id AND decided_at IS NULL
                RETURNING id;""")
                .single(call().bind("field_id", fieldId)
                        .bind("member_id", memberId)
                        .bind("outcome", FieldSuggestionOutcome.REPLACED))
                .map(row -> row.getInt("id"))
                .first();
    }

    /**
     * Holds the member's row until the running transaction ends, so two suggestions for the same answer made at
     * once follow each other instead of both finding nothing open and colliding on the second insert.
     *
     * @param memberId the member whose answers are suggested
     */
    public void lockAnswersOf(int memberId) {
        query("SELECT id FROM station_member WHERE id = :member_id FOR UPDATE;")
                .single(call().bind("member_id", memberId))
                .map(row -> row.getInt("id"))
                .first();
    }

    /**
     * The open suggestion for one member's answer to one field.
     *
     * @param fieldId  the field
     * @param memberId the member
     * @return the suggestion, or empty where nothing waits
     */
    public Optional<FieldSuggestion> findOpen(int fieldId, int memberId) {
        return query("""
                SELECT %s FROM profile_field_suggestion
                WHERE field_id = :field_id AND member_id = :member_id AND decided_at IS NULL;""", FieldSuggestion.COLUMNS)
                .single(call().bind("field_id", fieldId).bind("member_id", memberId))
                .map(FieldSuggestion.map())
                .first();
    }

    /**
     * An open suggestion by its id.
     *
     * @param id the suggestion
     * @return the suggestion, or empty where there is none or it was decided
     */
    public Optional<FieldSuggestion> findOpenById(int id) {
        return query("""
                SELECT %s FROM profile_field_suggestion
                WHERE id = :id AND decided_at IS NULL;""", FieldSuggestion.COLUMNS)
                .single(call().bind("id", id))
                .map(FieldSuggestion.map())
                .first();
    }

    /**
     * The open suggestions for one member's answers.
     *
     * @param memberId the member
     * @return the suggestions, oldest first
     */
    public List<FieldSuggestion> findOpenOfMember(int memberId) {
        return query("""
                SELECT %s FROM profile_field_suggestion
                WHERE member_id = :member_id AND decided_at IS NULL
                ORDER BY suggested_at, id;""", FieldSuggestion.COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(FieldSuggestion.map())
                .all();
    }

    /**
     * The open suggestions for the answers of a station's current members, oldest first.
     *
     * @param stationId the station
     * @return the suggestions
     */
    public List<FieldSuggestion> findOpenAtStation(int stationId) {
        return query("""
                SELECT %s FROM profile_field_suggestion
                WHERE decided_at IS NULL
                  AND member_id IN (SELECT id FROM station_member WHERE station_id = :station_id AND former = FALSE)
                ORDER BY suggested_at, id;""", FieldSuggestion.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FieldSuggestion.map())
                .all();
    }

    /**
     * Closes an open suggestion.
     *
     * @param id        the suggestion
     * @param outcome   how it ends
     * @param decidedBy the member deciding, or null for a withdrawal
     * @param reason    why it was denied, or null
     * @return whether it was still open, which is false for the second of two decisions
     */
    public boolean decide(
            int id, FieldSuggestionOutcome outcome, @Nullable Integer decidedBy, @Nullable String reason) {
        return query("""
                UPDATE profile_field_suggestion
                SET
                    decided_at = now(),
                    outcome    = :outcome,
                    decided_by = :decided_by,
                    reason     = :reason
                WHERE id = :id AND decided_at IS NULL;""")
                .single(call().bind("id", id)
                        .bind("outcome", outcome)
                        .bind("decided_by", decidedBy)
                        .bind("reason", reason))
                .update()
                .changed();
    }

    /**
     * Records the document of a suggestion, replacing the one it had.
     *
     * @param suggestionId the suggestion
     * @param fileName     the name the file arrived under
     * @param mimeType     the type it is kept as
     * @param sizeBytes    its size
     */
    public void putFile(int suggestionId, String fileName, String mimeType, long sizeBytes) {
        query("""
                INSERT INTO profile_field_suggestion_file(suggestion_id, file_name, mime_type, size_bytes)
                VALUES (:suggestion_id, :file_name, :mime_type, :size_bytes)
                ON CONFLICT (suggestion_id) DO UPDATE SET
                    file_name  = excluded.file_name,
                    mime_type  = excluded.mime_type,
                    size_bytes = excluded.size_bytes;""")
                .single(call().bind("suggestion_id", suggestionId)
                        .bind("file_name", fileName)
                        .bind("mime_type", mimeType)
                        .bind("size_bytes", sizeBytes))
                .insert();
    }

    /**
     * The document of a suggestion.
     *
     * @param suggestionId the suggestion
     * @return the document, or empty where none was handed in
     */
    public Optional<FieldSuggestionFile> findFile(int suggestionId) {
        return query("""
                SELECT %s FROM profile_field_suggestion_file
                WHERE suggestion_id = :suggestion_id;""", FieldSuggestionFile.COLUMNS)
                .single(call().bind("suggestion_id", suggestionId))
                .map(FieldSuggestionFile.map())
                .first();
    }

    /**
     * The documents of several suggestions at once, for a list of them.
     *
     * @param suggestionIds the suggestions
     * @return the documents by suggestion id; a suggestion without one is missing
     */
    public Map<Integer, FieldSuggestionFile> findFiles(Collection<Integer> suggestionIds) {
        if (suggestionIds.isEmpty()) return Map.of();
        return query("""
                SELECT %s FROM profile_field_suggestion_file
                WHERE suggestion_id = ANY(:ids);""", FieldSuggestionFile.COLUMNS)
                .single(call().bind("ids", List.copyOf(suggestionIds), PostgreSqlTypes.INTEGER))
                .map(FieldSuggestionFile.map())
                .all()
                .stream()
                .collect(Collectors.toMap(FieldSuggestionFile::suggestionId, file -> file));
    }

    /**
     * Forgets the document of a suggestion. The bytes in storage are the caller's to remove.
     *
     * @param suggestionId the suggestion
     * @return whether there was one
     */
    public boolean deleteFile(int suggestionId) {
        return query("DELETE FROM profile_field_suggestion_file WHERE suggestion_id = :suggestion_id;")
                .single(call().bind("suggestion_id", suggestionId))
                .delete()
                .changed();
    }
}
