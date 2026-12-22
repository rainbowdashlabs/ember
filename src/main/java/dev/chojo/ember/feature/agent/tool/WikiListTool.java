/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.entity.WikiListing;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.agent.service.AgentWikiService;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

/** Lists the folders and documents of one level of the wiki the member may see. */
@Singleton
public class WikiListTool extends WikiTool {
    private final AgentWikiService wiki;

    @Inject
    public WikiListTool(AgentWikiService wiki) {
        this.wiki = wiki;
    }

    @Override
    public String name() {
        return "wiki_list";
    }

    @Override
    public String description() {
        return "Lists the folders and documents of one level of the wiki the member may see. Without arguments it "
                + "lists the top level, with the partner stations' shared folders beside the station's own. "
                + "Give folderId to open a folder, and partner as well for a folder a partner shares.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder()
                .addIntegerProperty("folderId", "The folder to open; leave out for the top level")
                .addStringProperty("partner", "The partner station of a shared folder, as listed")
                .build();
    }

    @Override
    public ToolOutcome run(AgentContext context, JsonNode arguments) {
        JsonNode folderNode = arguments.path("folderId");
        boolean folderNamed = !folderNode.isMissingNode() && !folderNode.isNull();
        if (folderNamed && !folderNode.isIntegralNumber()) {
            return ToolOutcome.refused("The folderId has to be a whole number as listed.");
        }
        Integer folderId = folderNamed ? folderNode.asInt() : null;
        String partnerText = arguments.path("partner").asString("").strip();
        UUID partner = null;
        if (!partnerText.isEmpty()) {
            try {
                partner = UUID.fromString(partnerText);
            } catch (IllegalArgumentException e) {
                return ToolOutcome.refused("The partner is not a station id as listed.");
            }
        }
        var listing = wiki.list(context.session(), partner, folderId);
        var details = Json.MAPPER
                .createObjectNode()
                .put("folders", listing.folders().size())
                .put("documents", listing.documents().size());
        return ToolOutcome.result(describe(listing), details);
    }

    private static String describe(WikiListing listing) {
        if (listing.folders().isEmpty() && listing.documents().isEmpty()) return "This level is empty.";
        var text = new StringBuilder(DATA_NOTE).append("\n\n");
        if (!listing.folders().isEmpty()) text.append("Folders:\n");
        listing.folders().forEach(folder -> text.append("- folderId ")
                .append(folder.id())
                .append(partnerOf(folder.partner(), folder.stationName()))
                .append(": title \"")
                .append(escaped(folder.title()))
                .append("\"\n"));
        if (!listing.documents().isEmpty()) text.append("Documents:\n");
        listing.documents().forEach(document -> {
            text.append("- ref ")
                    .append(document.ref().text())
                    .append(": title \"")
                    .append(escaped(document.title()))
                    .append('"');
            if (!document.type().isEmpty()) text.append(", type ").append(document.type());
            String station = document.stationName();
            if (station != null)
                text.append(", shared by \"").append(escaped(station)).append('"');
            text.append('\n');
        });
        return text.toString();
    }

    private static String partnerOf(@Nullable UUID partner, @Nullable String stationName) {
        if (partner == null) return "";
        return " with partner " + partner + " (shared by \"" + escaped(String.valueOf(stationName)) + "\")";
    }
}
