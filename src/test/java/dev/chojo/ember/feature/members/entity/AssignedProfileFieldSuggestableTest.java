/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import dev.chojo.ember.feature.question.FieldType;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which audiences may suggest a new answer to a question instead of writing one. */
class AssignedProfileFieldSuggestableTest {

    private static AssignedProfileField asked(
            FieldType type,
            boolean readonly,
            boolean suggestable,
            @Nullable Boolean readonlyOverride,
            @Nullable Boolean suggestableOverride) {
        var config = ProfileFieldConfig.parse(suggestable ? "{\"suggestable\": true}" : "{}");
        var field = new ProfileField(1, 2, "Juleica", type, config, false, readonly, null, false, null, null, 0);
        var assignment = new ProfileFieldAssignment(
                3,
                1,
                ProfileFieldTarget.ROLE,
                ProfileFieldScope.MEMBER,
                null,
                0,
                null,
                readonlyOverride,
                null,
                suggestableOverride);
        return new AssignedProfileField(field, assignment, null);
    }

    @Test
    void aReadOnlyQuestionWithSuggestionsOnTakesThem() {
        assertTrue(asked(FieldType.DATE, true, true, null, null).suggestable());
    }

    @Test
    void aQuestionReadOnlyOnlyForThisAudienceTakesThem() {
        assertTrue(asked(FieldType.DATE, false, true, true, null).suggestable());
    }

    @Test
    void aWritableQuestionTakesNone() {
        assertFalse(asked(FieldType.DATE, false, true, null, null).suggestable());
        assertFalse(asked(FieldType.DATE, true, true, false, null).suggestable());
    }

    @Test
    void aCalculatedQuestionTakesNone() {
        assertFalse(asked(FieldType.AGE, true, true, null, null).suggestable());
    }

    @Test
    void aQuestionNamingMembersTakesNone() {
        assertFalse(asked(FieldType.MEMBER, true, true, null, null).suggestable());
    }

    @Test
    void theAudiencesOwnSettingWins() {
        assertFalse(asked(FieldType.DATE, true, true, null, false).suggestable());
        assertTrue(asked(FieldType.DATE, true, false, null, true).suggestable());
    }
}
