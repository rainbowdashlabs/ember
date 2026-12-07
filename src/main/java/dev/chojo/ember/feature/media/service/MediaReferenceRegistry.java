/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.media.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.content.entity.CellConfig;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.repository.ContentContainerRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Everything in a station that points at a file in its media library.
 *
 * <p>Three kinds of reference exist and all three are collected here:
 * <ul>
 *   <li><b>Cells</b> of the station's containers, which name a file in their content or their
 *       config. That reaches a rich article exactly as it reaches a page.</li>
 *   <li><b>Text bodies</b> that a member may drop an image into. An inline image carries the
 *       content hash in its URL, so a body contributes its references by having 64-character hex
 *       tokens pulled out of it.</li>
 *   <li><b>Attachments</b>, which name a file outright rather than by having it read out of text.</li>
 * </ul>
 *
 * <p>{@link #TEXT_BODIES} is an explicit list, and that is the price of this design worth stating
 * plainly: <b>a feature that gains a markdown body and forgets to register it here will have its
 * images pruned.</b> The alternative, recording a reference at save time, needs every writer of
 * every body to be honest instead, and there are more writers than there are columns.
 */
@Singleton
public class MediaReferenceRegistry {
    private static final Logger log = LoggerFactory.getLogger(MediaReferenceRegistry.class);

    /**
     * A lowercase hex SHA-256, which is how a media file is addressed inside a URL.
     */
    private static final Pattern CONTENT_HASH = Pattern.compile("[0-9a-f]{64}");

    /**
     * Every text body in the application a member can insert a media image into. Each query
     * takes {@code :station_id} and returns one {@code body} column.
     *
     * <p>The letters of an association's document templates take their pictures from the library of
     * the association's home station, so they count as that station's references.
     *
     * <p>Add a row here whenever a feature gains a markdown body that the media browser reaches.
     */
    private static final List<String> TEXT_BODIES = List.of(
            "SELECT content_markdown AS body FROM news WHERE station_id = :station_id;",
            "SELECT content_html AS body FROM news WHERE station_id = :station_id;",
            """
            SELECT c.text_content AS body
            FROM kb_file_content c
            JOIN kb_file f ON f.id = c.file_id
            WHERE f.station_id = :station_id;""",
            """
            SELECT t.description AS body
            FROM board_ticket t
            JOIN board b ON b.id = t.board_id
            WHERE b.station_id = :station_id;""",
            "SELECT description AS body FROM station_event WHERE station_id = :station_id;",
            "SELECT description AS body FROM event_template WHERE station_id = :station_id;",
            """
            SELECT concat_ws(' ', l.header::text, l.footer::text, l.body::text) AS body
            FROM document_template_letter l
            JOIN document_template t ON t.id = l.template_id
            WHERE t.station_id = :station_id
               OR t.cluster_id IN (SELECT c.id FROM cluster c WHERE c.home_station_id = :station_id);""",
            """
            SELECT e.rows::text AS body
            FROM letter_edge e
            WHERE e.station_id = :station_id
               OR e.cluster_id IN (SELECT c.id FROM cluster c WHERE c.home_station_id = :station_id);""");

    /**
     * References that name their file outright rather than mentioning it in prose. They are read
     * as joins, so no pattern has to match for them to be found. Each query takes
     * {@code :station_id} and returns an {@code id} and a {@code content_hash} column.
     */
    private static final List<String> STATED_REFERENCES = List.of("""
            SELECT f.id, f.content_hash
            FROM news_attachment a
            JOIN station_file f ON f.id = a.file_id
            JOIN news n ON n.id = a.news_id
            WHERE n.station_id = :station_id;""", """
            SELECT f.id, f.content_hash
            FROM station_page p
            JOIN station_file f ON f.id = p.og_image_id
            WHERE p.station_id = :station_id;""", """
            SELECT f.id, f.content_hash
            FROM event_attachment a
            JOIN station_file f ON f.id = a.file_id
            JOIN station_event e ON e.id = a.event_id
            WHERE e.station_id = :station_id;""", """
            SELECT f.id, f.content_hash
            FROM event_attachment a
            JOIN station_file f ON f.id = a.file_id
            JOIN event_group g ON g.id = a.event_group_id
            WHERE g.station_id = :station_id;""", """
            SELECT f.id, f.content_hash
            FROM event_template_attachment a
            JOIN station_file f ON f.id = a.file_id
            JOIN event_template t ON t.id = a.template_id
            WHERE t.station_id = :station_id;""", """
            SELECT f.id, f.content_hash
            FROM inventory_attachment a
            JOIN station_file f ON f.id = a.file_id
            WHERE f.station_id = :station_id;""");

    /** Whether an appointment or an appointment template keeps the file {@code f} back. */
    private static final String BY_EVENTS = """
            (EXISTS (SELECT 1 FROM event_attachment a WHERE a.file_id = f.id AND a.internal)
             OR EXISTS (SELECT 1 FROM event_template_attachment a WHERE a.file_id = f.id AND a.internal))""";

    /** Whether an inventory, a kind or a piece keeps the file {@code f} back. */
    private static final String BY_INVENTORY = """
            EXISTS (SELECT 1 FROM inventory_attachment a WHERE a.file_id = f.id AND a.internal)""";

    /** Whether nothing hands the file {@code f} out openly. */
    private static final String NOT_OPEN = """
            NOT EXISTS (SELECT 1 FROM event_attachment a WHERE a.file_id = f.id AND NOT a.internal)
            AND NOT EXISTS (SELECT 1 FROM news_attachment n WHERE n.file_id = f.id)
            AND NOT EXISTS (SELECT 1 FROM inventory_attachment a WHERE a.file_id = f.id AND NOT a.internal)""";

    private final ContentContainerRepository containers;

    @Inject
    public MediaReferenceRegistry(ContentContainerRepository containers) {
        this.containers = containers;
    }

    /**
     * Every media reference in the station, as the set of tokens that identify a file: its
     * content hash, and for the cells that were written before hashes, its numeric id.
     */
    public Set<String> collect(int stationId) {
        Set<String> out = new HashSet<>();
        for (var cell : containers.findAllCellsByStation(stationId)) {
            collectFromCell(cell.contentType(), cell.content(), cell.config(), out);
        }
        for (String sql : TEXT_BODIES) {
            collectFromText(sql, stationId, out);
        }
        collectStated(stationId, out);
        return out;
    }

    /**
     * Adds every reference a single cell makes: the content of an {@code IMAGE} cell, plus any
     * image field inside its config, including the ones buried in nested rows.
     */
    public void collectFromCell(CellContentType type, String content, CellConfig config, Set<String> out) {
        if (type == CellContentType.IMAGE && content != null && !content.isBlank()) {
            out.add(content.trim());
        }
        if (config == null) return;
        try {
            walkJsonForImageRefs(CellConfig.MAPPER.valueToTree(config), out);
        } catch (Exception e) {
            log.debug("Failed to walk cell config for file refs", e);
        }
    }

    /**
     * Adds every content hash the bodies the query returns mention. A body that cannot be read throws,
     * so pruning never concludes that nothing references a file on bad data.
     */
    private void collectFromText(String sql, int stationId, Set<String> out) {
        try {
            var bodies = query(sql)
                    .single(call().bind("station_id", stationId))
                    .map(row -> row.getString("body"))
                    .all();
            for (String body : bodies) {
                if (body == null || body.isBlank()) continue;
                var matcher = CONTENT_HASH.matcher(body);
                while (matcher.find()) {
                    out.add(matcher.group());
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to collect media references from a registered body", e);
        }
    }

    /**
     * How many news entries, events, event templates and inventory documents hand this file out. An
     * attachment is the one kind of reference that is stated rather than inferred, and the database
     * refuses to let a delete break it, so this is what lets the delete show what it is about to
     * break before it fails.
     */
    public int handedOutBy(int fileId) {
        return query("""
                        SELECT
                            (SELECT count(*) FROM news_attachment WHERE file_id = :file_id)
                            + (SELECT count(*) FROM event_attachment WHERE file_id = :file_id)
                            + (SELECT count(*) FROM event_template_attachment WHERE file_id = :file_id)
                            + (SELECT count(*) FROM inventory_attachment WHERE file_id = :file_id) AS cnt;""")
                .single(call().bind("file_id", fileId))
                .map(row -> row.getInt("cnt"))
                .first()
                .orElse(0);
    }

    /**
     * The files of a station that are handed out only by owners keeping them back, each with the permissions
     * that open it: {@link StationPermission#EVENT_INTERNAL} where an appointment, an event group or an
     * appointment template keeps it back, {@link StationPermission#INVENTORY_EDIT} where an inventory, a kind
     * or a piece does. A file kept back by both opens to either.
     *
     * <p>The library addresses a file by the hash of its bytes and hands it to anybody signed in,
     * which is right for the picture on a page and wrong for the plan of an appointment. A file that
     * only ever reaches a reader through an internal attachment is kept behind the same question
     * its owner asks, so that the list a screen draws and the library door cannot disagree.
     *
     * <p>A template's internal attachment keeps a file back the same way, because every event made
     * from the template will. A template's open attachment publishes nothing: no reader is handed a
     * file through a template, only through the events made from it.
     *
     * <p>A file kept back but also published elsewhere (hung openly on an appointment or an inventory, hung on
     * a news entry) is not kept back: it was handed out by that other act, and taking it off the library
     * would break what still shows it.
     */
    public Map<Integer, Set<StationPermission>> keptBackFiles(int stationId) {
        return query("""
                        SELECT id, by_events, by_inventory
                        FROM (SELECT f.id,
                                     %s AS by_events,
                                     %s AS by_inventory
                              FROM station_file f
                              WHERE f.station_id = :station_id
                                AND %s) kept
                        WHERE by_events OR by_inventory;""", BY_EVENTS, BY_INVENTORY, NOT_OPEN)
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(
                        row.getInt("id"), openers(row.getBoolean("by_events"), row.getBoolean("by_inventory"))))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * The permissions that open the file with these bytes, where it is one of {@link #keptBackFiles(int)}.
     *
     * @param stationId   the station whose library holds it
     * @param contentHash the hash the file is addressed by
     * @return the permissions any of which opens it, or none where it is not kept back
     */
    public Set<StationPermission> keptBackFrom(@Nullable Integer stationId, String contentHash) {
        if (stationId == null || contentHash == null || contentHash.isBlank()) return Set.of();
        return query("""
                        SELECT %s AS by_events, %s AS by_inventory
                        FROM station_file f
                        WHERE f.station_id = :station_id
                          AND f.content_hash = :content_hash
                          AND %s;""", BY_EVENTS, BY_INVENTORY, NOT_OPEN)
                .single(call().bind("station_id", stationId).bind("content_hash", contentHash))
                .map(row -> openers(row.getBoolean("by_events"), row.getBoolean("by_inventory")))
                .all()
                .stream()
                .flatMap(Set::stream)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Set<StationPermission> openers(boolean byEvents, boolean byInventory) {
        var openers = EnumSet.noneOf(StationPermission.class);
        if (byEvents) openers.add(StationPermission.EVENT_INTERNAL);
        if (byInventory) openers.add(StationPermission.INVENTORY_EDIT);
        return openers;
    }

    private void collectStated(int stationId, Set<String> out) {
        for (String sql : STATED_REFERENCES) {
            query(sql)
                    .single(call().bind("station_id", stationId))
                    .map(row -> {
                        out.add(String.valueOf(row.getInt("id")));
                        String hash = row.getString("content_hash");
                        if (hash != null && !hash.isBlank()) out.add(hash);
                        return null;
                    })
                    .all();
        }
    }

    private void walkJsonForImageRefs(@Nullable JsonNode node, Set<String> out) {
        if (node == null || node.isNull()) return;
        if (node.isObject()) {
            var typeNode = node.get("contentType");
            if (typeNode != null && "IMAGE".equals(typeNode.asString())) {
                var contentNode = node.get("content");
                if (contentNode != null && !contentNode.isNull()) {
                    String v = contentNode.asString();
                    if (v != null && !v.isBlank()) out.add(v.trim());
                }
            }
            for (Map.Entry<String, JsonNode> entry : node.properties()) {
                String name = entry.getKey();
                var value = entry.getValue();
                if (("imageHash".equals(name) || "ogImageId".equals(name)) && value != null && !value.isNull()) {
                    out.add(value.asString());
                } else if ("imageHashes".equals(name) && value != null && value.isArray()) {
                    value.forEach(v -> out.add(v.asString()));
                } else {
                    walkJsonForImageRefs(value, out);
                }
            }
        } else if (node.isArray()) {
            node.forEach(child -> walkJsonForImageRefs(child, out));
        }
    }
}
