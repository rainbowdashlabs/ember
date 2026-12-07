/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.media.service;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.board.entity.TicketPriority;
import dev.chojo.ember.feature.content.entity.CellConfig;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.events.entity.AppointmentOwner;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventAttachmentRepository;
import dev.chojo.ember.feature.events.repository.EventTemplateRepository;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashSet;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.*;

class MediaReferenceRegistryTest extends RepositoryTestBase {
    private static MediaReferenceRegistry registry;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int pageId;
    private static int containerId;

    /**
     * A media file is addressed by the hash of its bytes, so a body references one by carrying
     * that hash inside a URL. These stand in for real uploads.
     */
    private static final String CELL_HASH = "a".repeat(64);

    private static final String NEWS_HASH = "b".repeat(64);
    private static final String KB_HASH = "c".repeat(64);
    private static final String TICKET_HASH = "d".repeat(64);
    private static final String EVENT_HASH = "e".repeat(64);
    private static final String TEMPLATE_HASH = "f".repeat(64);

    @BeforeAll
    static void setup() {
        registry = new MediaReferenceRegistry(contentContainerRepo);
        station = stationRepo.create("MediaReferenceStation");
        account = accountRepo.create("media-ref@test.com", "Media", "Reference");
        member = stationMemberRepo.create(station.id(), account.id());
        pageId = pageRepo.create(station.id(), "Reference Page", "reference-page", null, member.id())
                .id();
        containerId = contentContainerRepo.create(station.id()).id();
        pageRepo.setContainer(pageId, containerId);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private static String url(String hash) {
        return "![Bild](/api/v1/public/media/" + station.uid() + "/" + hash + ")";
    }

    @Test
    void everyRegisteredBodyContributesItsReferences() {
        int rowId = contentContainerRepo.insertRow(containerId, 0);
        contentContainerRepo.insertCell(rowId, 0, 100.0, CellContentType.IMAGE, CELL_HASH, CellConfig.EMPTY);

        var news = newsRepo.create(
                station.id(), "Mit Bild", url(NEWS_HASH), "<p></p>", new MemberIdentity(station.uid(), member.uid()));

        var board = boardRepo.create(station.id(), "Referenzboard", null, "REF");
        var lane = boardRepo.createLane(board.id(), "Offen", null, 0);
        var creator = new MemberIdentity(station.uid(), member.uid());
        var ticket = boardTicketRepo.createTicket(
                board.id(), lane.id(), 1, "Ticket", url(TICKET_HASH), null, TicketPriority.MEDIUM, null, 0, creator);

        query("INSERT INTO station_event(station_id, name, description, start_time, end_time)"
                        + " VALUES (:station_id, 'Übung', :description, now(), now());")
                .single(call().bind("station_id", station.id()).bind("description", url(EVENT_HASH)))
                .insert();
        query(
                        "INSERT INTO event_template(station_id, name, description) VALUES (:station_id, 'Vorlage', :description);")
                .single(call().bind("station_id", station.id()).bind("description", url(TEMPLATE_HASH)))
                .insert();

        var kbFile = knowledgeBaseRepo.createFile(
                station.id(), null, "Artikel", "", KbFileType.MARKDOWN, "text/markdown", 0, null, member.id());
        knowledgeBaseRepo.storeTextContent(kbFile.id(), url(KB_HASH));

        try {
            var referenced = new HashSet<>(registry.collect(station.id()));
            assertTrue(referenced.contains(CELL_HASH), "a cell of a page");
            assertTrue(referenced.contains(NEWS_HASH), "a news body");
            assertTrue(referenced.contains(TICKET_HASH), "a ticket description");
            assertTrue(referenced.contains(EVENT_HASH), "an event description");
            assertTrue(referenced.contains(TEMPLATE_HASH), "an event template description");
            assertTrue(referenced.contains(KB_HASH), "a knowledge-base article");
        } finally {
            knowledgeBaseRepo.purgeFile(kbFile.id());
            boardTicketRepo.deleteTicket(ticket.id());
            boardRepo.delete(board.id());
            newsRepo.delete(news.id());
            contentContainerRepo.deleteRows(containerId);
        }
    }

    @Test
    void aPagesSocialImageCountsAsAReference() {
        var file = mediaFileRepo.create(null, station.id(), "0".repeat(64), "og.png", "image/png", 8);
        try {
            pageRepo.updateMeta(pageId, "Reference Page", "reference-page", null, null, file.id());
            var referenced = registry.collect(station.id());
            assertTrue(
                    referenced.contains(file.contentHash()),
                    "pruning a page's social image would take the preview off every share of it");
        } finally {
            pageRepo.updateMeta(pageId, "Reference Page", "reference-page", null, null, null);
            mediaFileRepo.delete(file.id());
        }
    }

    @Test
    void anAttachedFileIsNamedOutrightRatherThanRead() {
        var file = mediaFileRepo.create(null, station.id(), "1".repeat(64), "flyer.pdf", "application/pdf", 8);
        var news = newsRepo.create(
                station.id(), "Ohne Bild", "Nur Text", "<p></p>", new MemberIdentity(station.uid(), member.uid()));
        query("INSERT INTO news_attachment(news_id, file_id) VALUES (:news_id, :file_id);")
                .single(call().bind("news_id", news.id()).bind("file_id", file.id()))
                .insert();
        try {
            var referenced = registry.collect(station.id());
            assertTrue(referenced.contains(file.contentHash()));
            assertTrue(referenced.contains(String.valueOf(file.id())));
            assertEquals(1, registry.handedOutBy(file.id()));
        } finally {
            query("DELETE FROM news_attachment WHERE file_id = :file_id;")
                    .single(call().bind("file_id", file.id()))
                    .delete();
            newsRepo.delete(news.id());
            mediaFileRepo.delete(file.id());
        }
    }

    @Test
    void aFileNothingHandsOutIsNotHandedOut() {
        assertEquals(0, registry.handedOutBy(99999));
    }

    /**
     * A file an event hands over is referenced, or a prune would take the bytes of it.
     *
     * <p>The prune deletes what it believes unused from storage before the row, and the row is what
     * the database refuses to lose. Leaving an event out of the registry therefore does not end in
     * a refusal: it ends with the bytes gone and the attachment pointing at nothing.
     */
    @Test
    void aFileAnEventHandsOverIsNamedOutrightToo() {
        var file = mediaFileRepo.create(null, station.id(), "2".repeat(64), "laufzettel.pdf", "application/pdf", 8);
        var event = someEvent();
        int attachment = attachTo(event, file.id(), false);
        try {
            var referenced = registry.collect(station.id());
            assertTrue(referenced.contains(file.contentHash()));
            assertTrue(referenced.contains(String.valueOf(file.id())));
            assertEquals(1, registry.handedOutBy(file.id()));
        } finally {
            detach(attachment);
            eventRepo.delete(event);
            mediaFileRepo.delete(file.id());
        }
    }

    /**
     * What an event keeps back is kept back at the library door as well.
     *
     * <p>The library hands a file to anybody signed in who knows the hash of its bytes, which would
     * make the event's own refusal a formality. A file somebody has published elsewhere is another
     * matter: it was handed out by that act, and hiding it here would only break what shows it.
     */
    @Test
    void aFileOnlyAnInternalAttachmentHandsOutIsKeptBack() {
        var kept = mediaFileRepo.create(null, station.id(), "3".repeat(64), "einsatzplan.pdf", "application/pdf", 8);
        var alsoOpen = mediaFileRepo.create(null, station.id(), "4".repeat(64), "beides.pdf", "application/pdf", 8);
        var event = someEvent();
        int internal = attachTo(event, kept.id(), true);
        int bothWays = attachTo(event, alsoOpen.id(), true);
        int openly = attachTo(event, alsoOpen.id(), false);
        try {
            assertTrue(keptBack(station.id(), kept.contentHash()));
            assertTrue(registry.keptBackFiles(station.id()).containsKey(kept.id()));

            assertFalse(
                    keptBack(station.id(), alsoOpen.contentHash()),
                    "the same file handed out openly by the same event is not kept back");
            assertFalse(registry.keptBackFiles(station.id()).containsKey(alsoOpen.id()));
        } finally {
            detach(internal);
            detach(bothWays);
            detach(openly);
            eventRepo.delete(event);
            mediaFileRepo.delete(kept.id());
            mediaFileRepo.delete(alsoOpen.id());
        }
    }

    /**
     * A file a template hands every event made from it is referenced and counted, or a prune or a
     * delete would take it from the template before any event was made.
     */
    @Test
    void aFileATemplateHandsOverIsNamedOutrightAndCounted() {
        var file = mediaFileRepo.create(null, station.id(), "7".repeat(64), "plan.pdf", "application/pdf", 8);
        var templates = new EventTemplateRepository();
        var template = templates.create(station.id(), "Vorlage mit Datei");
        var attachments = new EventAttachmentRepository();
        var attachment = attachments.attach(AppointmentOwner.TEMPLATE, template.id(), file.id(), null, false);
        try {
            var referenced = registry.collect(station.id());
            assertTrue(referenced.contains(file.contentHash()));
            assertTrue(referenced.contains(String.valueOf(file.id())));
            assertEquals(1, registry.handedOutBy(file.id()));
            assertFalse(
                    keptBack(station.id(), file.contentHash()),
                    "an open template file is not kept back, and not published either");
        } finally {
            attachments.detach(AppointmentOwner.TEMPLATE, attachment.id());
            templates.delete(template.id());
            mediaFileRepo.delete(file.id());
        }
    }

    /**
     * What a template keeps back is kept back at the library door, as every event made from it will
     * keep it back. A template handing the file over openly does not publish it: nobody is handed a
     * file through a template.
     */
    @Test
    void aFileATemplateKeepsBackIsKeptBack() {
        var file = mediaFileRepo.create(null, station.id(), "8".repeat(64), "intern.pdf", "application/pdf", 8);
        var templates = new EventTemplateRepository();
        var keeping = templates.create(station.id(), "Vorlage intern");
        var opening = templates.create(station.id(), "Vorlage offen");
        var attachments = new EventAttachmentRepository();
        var kept = attachments.attach(AppointmentOwner.TEMPLATE, keeping.id(), file.id(), null, true);
        var open = attachments.attach(AppointmentOwner.TEMPLATE, opening.id(), file.id(), null, false);
        try {
            assertTrue(keptBack(station.id(), file.contentHash()));
            assertTrue(registry.keptBackFiles(station.id()).containsKey(file.id()));
        } finally {
            attachments.detach(AppointmentOwner.TEMPLATE, kept.id());
            attachments.detach(AppointmentOwner.TEMPLATE, open.id());
            templates.delete(keeping.id());
            templates.delete(opening.id());
            mediaFileRepo.delete(file.id());
        }
    }

    @Test
    void aFileNoEventKeepsBackIsNotKeptBack() {
        var file = mediaFileRepo.create(null, station.id(), "5".repeat(64), "frei.pdf", "application/pdf", 8);
        try {
            assertFalse(keptBack(station.id(), file.contentHash()));
            assertFalse(keptBack(station.id(), null));
            assertFalse(keptBack(null, file.contentHash()));
        } finally {
            mediaFileRepo.delete(file.id());
        }
    }

    private static int someEvent() {
        return eventRepo
                .create(
                        station.id(),
                        "Dateiabend",
                        "",
                        StationEvent.EventType.ONE_TIME,
                        null,
                        Instant.parse("2026-05-12T18:00:00Z"),
                        Instant.parse("2026-05-12T20:00:00Z"),
                        null,
                        false,
                        RegistrationDeadline.none(),
                        false,
                        null,
                        null,
                        null,
                        null)
                .id();
    }

    private static int attachTo(int eventId, int fileId, boolean internal) {
        return query("""
                        INSERT INTO event_attachment(event_id, file_id, internal)
                        VALUES (:event_id, :file_id, :internal) RETURNING id;""")
                .single(call().bind("event_id", eventId).bind("file_id", fileId).bind("internal", internal))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    private static void detach(int attachmentId) {
        query("DELETE FROM event_attachment WHERE id = :id;")
                .single(call().bind("id", attachmentId))
                .delete();
    }

    @Test
    void cellConfigIsWalkedForImageFields() {
        var out = new HashSet<String>();
        var gallery = CellConfig.parse(
                CellContentType.IMAGE_GALLERY,
                CellConfig.MAPPER.readTree(
                        "{\"items\":[{\"imageHash\":\"%s\"},{\"imageHash\":\"%s\"}]}".formatted(CELL_HASH, NEWS_HASH)));
        registry.collectFromCell(CellContentType.IMAGE_GALLERY, "", gallery, out);
        assertTrue(out.contains(CELL_HASH), "a gallery item names its image inside the cell config");
        assertTrue(out.contains(NEWS_HASH));

        out.clear();
        registry.collectFromCell(CellContentType.IMAGE, "  ", null, out);
        assertTrue(out.isEmpty(), "a blank image cell references nothing");
    }

    @Test
    void nestedRowsAreRecursedInto() {
        var out = new HashSet<String>();
        var nested = CellConfig.parse(
                CellContentType.NESTED_ROWS,
                CellConfig.MAPPER.readTree(("{\"rows\":[{\"cells\":["
                                + "{\"contentType\":\"IMAGE\",\"content\":\"%s\"},"
                                + "{\"contentType\":\"IMAGE\",\"content\":null},"
                                + "{\"contentType\":\"MARKDOWN\",\"content\":\"text\"}]}]}")
                        .formatted(KB_HASH)));
        registry.collectFromCell(CellContentType.NESTED_ROWS, "", nested, out);
        assertTrue(
                out.contains(KB_HASH),
                "a nested row carries its cells inside the config, so the walk has to recurse into it");
        assertEquals(1, out.size(), "only the cells that name an image contribute");
    }

    /** Whether the file is kept back from somebody holding no internal permission. */
    private boolean keptBack(@Nullable Integer stationId, @Nullable String contentHash) {
        return !registry.keptBackFrom(stationId, contentHash).isEmpty();
    }
}
