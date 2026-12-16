/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.feature.question.FieldType;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * An open suggested answer as one reader sees it, with the answer it would replace.
 *
 * @param id           the suggestion
 * @param member       the member whose answer it is
 * @param fieldId      the station field
 * @param fieldName    the field's name
 * @param fieldType    the field's type, which decides how both answers are shown
 * @param currentValue the answer the member has now, or null where there is none
 * @param value        the suggested answer
 * @param note         what the suggester wrote for the people deciding, or null
 * @param suggestedAt  when it was suggested
 * @param suggestedBy  who suggested it, or null once they are gone
 * @param fileName     the name of the document handed in with it, or null where there is none
 * @param fileType     the type the document is kept as, or null where there is none
 * @param decidable    whether this reader may approve or deny it
 */
public record FieldSuggestionView(
        int id,
        MemberIdentity member,
        int fieldId,
        String fieldName,
        FieldType fieldType,
        @Nullable String currentValue,
        String value,
        @Nullable String note,
        Instant suggestedAt,
        @Nullable MemberIdentity suggestedBy,
        @Nullable String fileName,
        @Nullable String fileType,
        boolean decidable) {}
