/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import dev.chojo.ember.feature.quiz.entity.AiVendor;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What a person asks the wiki writer for in the start dialog.
 *
 * @param topic      what the article is about, or {@code null} when documents are picked
 * @param documents  the wiki documents to read first, as refs like {@code wiki:12}; may be empty with a topic
 * @param folderId   the folder a new article goes into, or {@code null} for the top of the wiki
 * @param fileId     the article to update instead, or {@code null} for a new one
 * @param convention the convention document as a ref, or {@code null} for the station's default, if it has one
 * @param note       a note for the agent, such as the audience, or {@code null}
 * @param vendor     the AI provider to use; a request without one is refused
 * @param model      the model to use, or {@code null} for the station's chosen one
 */
public record WikiAgentRequest(
        @Nullable String topic,
        @Nullable List<String> documents,
        @Nullable Integer folderId,
        @Nullable Integer fileId,
        @Nullable String convention,
        @Nullable String note,
        @Nullable AiVendor vendor,
        @Nullable String model) {}
