/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.service.InventoryShareService;
import dev.chojo.ember.feature.federation.service.LendingService;
import dev.chojo.ember.feature.inventory.entity.Glyph;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.inventory.service.InventorySetService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Seeds demo lending requests, chat messages, and inventory blocks between stations.
 */
@Singleton
public class DemoLendingSeeder implements DemoPerStationSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoLendingSeeder.class);
    private static final String BEER_TABLE = "Biertisch";
    private static final String BEER_BENCH = "Bierbank";

    private final LendingService lendingService;
    private final InventoryShareService shareService;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final InventorySetService setService;
    private final InventoryPictureService pictureService;
    private final DemoClock clock;

    @Inject
    public DemoLendingSeeder(
            LendingService lendingService,
            InventoryShareService shareService,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            InventorySetService setService,
            InventoryPictureService pictureService,
            DemoClock clock) {
        this.clock = clock;
        this.setService = setService;
        this.pictureService = pictureService;
        this.lendingService = lendingService;
        this.shareService = shareService;
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
    }

    /**
     * Runs after the federation band because the requests are exchanged with the partner station.
     */
    @Override
    public int order() {
        return FEDERATED_MODULES;
    }

    @Override
    public void seedStation(DemoRunContext run, DemoStationContext station) {
        var federation = run.federation();
        seed(
                clock.of(station.station()).today(),
                station.stationId(),
                federation.partnerStationId(),
                station.adminMember().id(),
                federation.partnerMemberId());
        log.info("Demo: Created lending data");
    }

    /**
     * Seeds lending demo data between two federated stations.
     *
     * <p>The radio shelf holds more pieces than its loans take up, so a partner always finds some of it
     * on offer: a piece set aside for an approved loan is not offered again.
     *
     * @param today            the primary station's today, which the lending periods are placed around
     * @param stationId        the primary station ID
     * @param partnerStationId the partner station ID
     * @param createdBy        the member ID who creates the requests
     */
    public void seed(LocalDate today, int stationId, int partnerStationId, int createdBy, int partnerMemberId) {
        var partnerFeuerloescher = partnerStock(
                partnerStationId,
                "Feuerlöscher",
                "Geprüfte Feuerlöscher für Übungen und Veranstaltungen. Die **Prüfplakette** ist aktuell, "
                        + "benutzte Löscher bitte als benutzt melden.",
                new Glyph("fire-extinguisher", "#dc2626"),
                List.of(
                        new Kind(
                                "Feuerlöscher ABC 6 kg",
                                "Pulverlöscher für fast alles",
                                "Pulverlöscher der Brandklassen **A, B und C**. Für die Löschübung mit dem "
                                        + "Übungsfeuer geeignet.",
                                ids("FL-%03d", 1, 4)),
                        new Kind(
                                "Feuerlöscher CO2 5 kg",
                                "Für Elektrik und Küche",
                                "Kohlendioxidlöscher für **elektrische Anlagen**. Hinterlässt keine Rückstände.",
                                ids("FL-%03d", 5, 6))),
                List.of());

        var partnerSchlaeuche = partnerStock(
                partnerStationId,
                "Schläuche",
                "Gerollte Druckschläuche mit Storz-Kupplungen. Bitte **gereinigt und trocken** zurückgeben.",
                Glyph.of("boxes-stacked", "#b91c1c"),
                List.of(
                        new Kind(
                                "B-Schlauch 20 m",
                                "Für die Versorgung",
                                "Für die **Wasserversorgung** vom Hydranten oder von der Pumpe.",
                                ids("S-%03d", 1, 6)),
                        new Kind(
                                "C-Schlauch 15 m",
                                "Für den Angriff",
                                "Für den **Löschangriff**, leicht genug für die Jugend.",
                                ids("S-%03d", 7, 12))),
                List.of());

        var partnerZelte = partnerStock(
                partnerStationId,
                "Zelte",
                "Zelte für Zeltlager und Feste. Heringe und Abspannleinen liegen in der Tasche bei.",
                new Glyph("tent", "#15803d"),
                List.of(
                        new Kind(
                                "Mannschaftszelt 6x4 m",
                                "Für acht Feldbetten",
                                "Großes Schlafzelt für **acht Feldbetten**. Zum Aufbau braucht es vier Personen.",
                                ids("Z-%03d", 1, 2)),
                        new Kind(
                                "Faltzelt 3x3 m",
                                "In zwei Minuten aufgebaut",
                                "Pavillon mit Scherengestell, in **zwei Minuten** aufgebaut. Seitenwände auf Anfrage.",
                                ids("Z-%03d", 3, 5))),
                List.of());

        var partnerFunk = partnerStock(
                partnerStationId,
                "Funkgeräte",
                "Handfunkgeräte für Übungen und Veranstaltungen, **geladen** und mit Ladeschale.",
                new Glyph("walkie-talkie", "#7c3aed"),
                List.of(
                        new Kind(
                                "Motorola DP4401",
                                "Mit Display und Notruftaste",
                                "Digitales Handfunkgerät mit **Display** und **Notruftaste**.",
                                ids("FU-%02d", 1, 6)),
                        new Kind(
                                "Hytera PD485",
                                "Leicht und robust, für die Jugend",
                                "Leichtes und robustes Gerät, gut für die **Jugendfeuerwehr**.",
                                ids("FU-%02d", 7, 14)),
                        new Kind(
                                "Mehrfachladestation",
                                "Lädt sechs Geräte zugleich",
                                "Lädt **sechs Geräte** zugleich. Netzteil liegt bei.",
                                ids("LS-%02d", 1, 3))),
                List.of(new Stock(
                        "FK-01",
                        "Funkkoffer mit Headsets",
                        "Koffer mit **sechs Headsets** und Sprechtasten, passend zu den Motorola-Geräten.")));

        var partnerGarnituren = partnerStock(
                partnerStationId,
                "Bierzeltgarnituren",
                "Tische und Bänke für Feste. Am einfachsten als **Garnitur** ausleihen: ein Tisch und zwei Bänke.",
                new Glyph("chair", "#a16207"),
                List.of(
                        new Kind(
                                BEER_TABLE,
                                "220 x 50 cm",
                                "Klapptisch, **220 x 50 cm**, mit Holzplatte.",
                                ids("BG-T%02d", 1, 6)),
                        new Kind(
                                BEER_BENCH,
                                "220 cm, für drei Personen",
                                "Klappbank, **220 cm** lang, für drei Personen.",
                                ids("BG-B%02d", 1, 12))),
                List.of());
        beerTentSets(partnerStationId, partnerGarnituren);

        var partnerStrom = partnerStock(
                partnerStationId,
                "Strom und Licht",
                "Beleuchtung und Stromversorgung für Einsatzstellen und Feste.",
                new Glyph("bolt", "#ca8a04"),
                List.of(
                        new Kind(
                                "LED-Flutlicht",
                                "Auf Stativ, 50 W",
                                "LED-Strahler mit **50 W** auf ausziehbarem Stativ.",
                                ids("L-%02d", 1, 4)),
                        new Kind(
                                "Kabeltrommel 25 m",
                                "Mit drei Steckdosen",
                                "Kabeltrommel mit **25 m** Leitung und drei Schutzkontaktsteckdosen.",
                                ids("KT-%02d", 1, 4))),
                List.of(
                        new Stock(
                                "SE-01",
                                "Stromerzeuger 2,8 kVA",
                                "Tragbarer Stromerzeuger mit **2,8 kVA**. Wird **vollgetankt** übergeben und so zurückerwartet.")));

        var partnerSpiele = partnerStock(
                partnerStationId,
                "Spiele",
                "Spiele für Zeltlager, Sommerfest und Jugendabend.",
                new Glyph("dice", "#db2777"),
                List.of(),
                List.of(
                        new Stock(null, "Kubb", "Wurfspiel aus Holz für **zwei Mannschaften**, draußen auf Rasen."),
                        new Stock(
                                null,
                                "Riesen-Jenga",
                                "Holzturm aus **54 großen Klötzen**, wächst auf über einen Meter."),
                        new Stock(null, "Leitergolf", "Zwei Leitern und sechs Bolas, für draußen."),
                        new Stock(
                                null,
                                "Activity",
                                "Brettspiel zum Erklären, Zeichnen und Vormachen, ab **vier Personen**."),
                        new Stock(
                                null,
                                "Tischkicker",
                                "Standkicker in Turniergröße. Zum Transport braucht es **zwei Personen**."),
                        new Stock(null, "Wikingerschach", "Wurfspiel mit König und zehn Kubbs, im Stoffbeutel.")));

        for (var shelf : List.of(
                partnerFeuerloescher,
                partnerSchlaeuche,
                partnerZelte,
                partnerFunk,
                partnerGarnituren,
                partnerStrom,
                partnerSpiele)) {
            offerToPartners(partnerStationId, shelf.id());
        }

        var approvedRequest = lendingService.createRequest(
                stationId, partnerStationId, today.plusDays(7), today.plusDays(14), createdBy, null, null, "");
        lendingService.addRequestItem(approvedRequest.id(), partnerFeuerloescher.id(), null, null, 2, null);
        lendingService.approveRequest(approvedRequest.id(), partnerStationId);

        lendingService.sendMessage(
                approvedRequest.id(),
                stationId,
                createdBy,
                "Admin",
                "Wir benötigen 2 Feuerlöscher für unsere Übung nächste Woche.");
        lendingService.sendMessage(
                approvedRequest.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Kein Problem, die stehen bereit. Können ab Montag abgeholt werden.");

        var requestedRequest = lendingService.createRequest(
                stationId, partnerStationId, today.plusDays(21), today.plusDays(28), createdBy, null, null, "");
        lendingService.addRequestItem(requestedRequest.id(), partnerSchlaeuche.id(), null, null, 3, null);

        lendingService.sendMessage(
                requestedRequest.id(),
                stationId,
                createdBy,
                "Admin",
                "Für den Kreiswettbewerb bräuchten wir 3 zusätzliche Schläuche.");

        var returnedRequest = lendingService.createRequest(
                stationId, partnerStationId, today.minusDays(30), today.minusDays(23), createdBy, null, null, "");
        lendingService.addRequestItem(returnedRequest.id(), partnerZelte.id(), null, null, 1, null);
        lendingService.approveRequest(returnedRequest.id(), partnerStationId);
        lendingService.markLent(returnedRequest.id(), partnerStationId);
        lendingService.markReturned(returnedRequest.id(), partnerStationId);

        lendingService.sendMessage(
                returnedRequest.id(),
                stationId,
                createdBy,
                "Admin",
                "Danke für das Zelt! War super für unser Zeltlager.");
        lendingService.sendMessage(
                returnedRequest.id(), partnerStationId, partnerMemberId, "Partner Manager", "Gerne, jederzeit wieder!");

        var walkieTalkies = inventoryRepository.create(
                stationId, "Funkgeräte", InventoryType.INTERNAL, false, false, Glyph.of("walkie-talkie", "#0f766e"));
        inventoryRepository.setDescription(
                walkieTalkies.id(),
                "Handfunkgeräte der Wache, **geladen** und mit Ladeschale. Bitte vollständig zurückgeben.");
        var wt1 = inventoryRepository.createItem(walkieTalkies.id(), "FG-001", "Motorola DP1400", null, null);
        var wt2 = inventoryRepository.createItem(walkieTalkies.id(), "FG-002", "Motorola DP1400", null, null);
        var wt3 = inventoryRepository.createItem(walkieTalkies.id(), "FG-003", "Motorola DP1400", null, null);
        var wt4 = inventoryRepository.createItem(walkieTalkies.id(), "FG-004", "Motorola DP1400", null, null);
        var wt7 = inventoryRepository.createItem(walkieTalkies.id(), "FG-007", "Motorola DP1400", null, null);
        var wt8 = inventoryRepository.createItem(walkieTalkies.id(), "FG-008", "Motorola DP1400", null, null);
        var goodRadio = inventoryRepository.createItem(walkieTalkies.id(), "FG-005", "Motorola DP3441e", null, null);
        var otherGoodRadio =
                inventoryRepository.createItem(walkieTalkies.id(), "FG-006", "Motorola DP3441e", null, null);

        var goodRadios = artRepository.create(
                walkieTalkies.id(), "Motorola DP3441e", "Die guten Geräte", 10, new Glyph("walkie-talkie", "#2563eb"));
        artRepository.setArt(goodRadios.id(), List.of(goodRadio.id(), otherGoodRadio.id()));
        artRepository.setDescription(
                goodRadios.id(), "Digitales Handfunkgerät mit **Display**, **GPS** und Notruftaste.");
        inventoryRepository.setItemDescription(
                goodRadio.id(), "Dieses Gerät leihen wir einzeln aus. Es kommt mit **Ersatzakku** und Gürtelclip.");
        var everydayRadios = artRepository.create(
                walkieTalkies.id(),
                "Motorola DP1400",
                "Die Geräte für jeden Tag",
                20,
                new Glyph("walkie-talkie", "#0f766e"));
        artRepository.setArt(everydayRadios.id(), List.of(wt1.id(), wt2.id(), wt3.id(), wt4.id(), wt7.id(), wt8.id()));
        artRepository.setDescription(
                everydayRadios.id(), "Einfaches Handfunkgerät ohne Display, **robust** und lange Akkulaufzeit.");

        offerToPartners(stationId, walkieTalkies.id());
        shareService.setArtShare(stationId, goodRadios.id(), ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        shareService.setItemShare(stationId, goodRadio.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var lentRequest = lendingService.createRequest(
                partnerStationId, stationId, today.minusDays(3), today.plusDays(4), createdBy, null, null, "");
        lendingService.addRequestItem(lentRequest.id(), walkieTalkies.id(), wt1.id(), null, 1, null);
        lendingService.addRequestItem(lentRequest.id(), walkieTalkies.id(), wt2.id(), null, 1, null);
        lendingService.approveRequest(lentRequest.id(), stationId);
        lendingService.markLent(lentRequest.id(), stationId);

        lendingService.sendMessage(
                lentRequest.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Könnten wir uns 2 Funkgeräte für unser Wochenende ausleihen?");
        lendingService.sendMessage(lentRequest.id(), stationId, createdBy, "Admin", "Klar, kommt sie einfach abholen.");

        var incomingPending = lendingService.createRequest(
                partnerStationId, stationId, today.plusDays(14), today.plusDays(16), createdBy, null, null, "");
        lendingService.addRequestItem(incomingPending.id(), walkieTalkies.id(), null, null, 3, null);

        lendingService.sendMessage(
                incomingPending.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Für unsere Übung am übernächsten Wochenende bräuchten wir 3 Funkgeräte.");

        var aboutToLend = lendingService.createRequest(
                partnerStationId, stationId, today.plusDays(1), today.plusDays(5), createdBy, null, null, "");
        lendingService.addRequestItem(aboutToLend.id(), walkieTalkies.id(), null, null, 2, null);
        lendingService.approveRequest(aboutToLend.id(), stationId);

        lendingService.sendMessage(
                aboutToLend.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Wir bräuchten 2 Funkgeräte für die Übung am Wochenende.");
        lendingService.sendMessage(
                aboutToLend.id(), stationId, createdBy, "Admin", "Geht klar, könnt ihr morgen abholen.");

        var overdueRequest = lendingService.createRequest(
                partnerStationId, stationId, today.minusDays(14), today.minusDays(7), createdBy, null, null, "");
        lendingService.addRequestItem(overdueRequest.id(), walkieTalkies.id(), null, null, 1, null);
        lendingService.approveRequest(overdueRequest.id(), stationId);
        lendingService.markLent(overdueRequest.id(), stationId);

        lendingService.sendMessage(
                overdueRequest.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Können wir ein Funkgerät für die Übung letzte Woche ausleihen?");
        lendingService.sendMessage(overdueRequest.id(), stationId, createdBy, "Admin", "Klar, nehmt eins mit.");

        lendingService.createBlock(
                partnerStationId,
                new LendingService.BlockTarget(null, null, List.of(), null),
                today.plusMonths(1).withDayOfMonth(1),
                today.plusMonths(1).withDayOfMonth(3),
                "Kreisfeuerwehrtag");

        log.info("Demo: Created lending requests, messages, and blocks");
    }

    /**
     * Puts a whole inventory on offer to every partner, which a demo station has to do
     * before anything of it can be found: sharing is opt-in and an unshared shelf is invisible.
     */
    private void offerToPartners(int stationId, int inventoryId) {
        shareService.setInventoryShare(stationId, inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
    }

    /**
     * The partner's beer tent sets of one table and two benches, with a drawn picture of the table, the
     * bench, the set and the shelf.
     *
     * <p>Made once, like the shelf: every full station borrows from the same partner, and the second
     * station finds the set already there. A picture that cannot be stored leaves its row without one, which
     * the catalog shows with the shelf's symbol instead.
     */
    private void beerTentSets(int partnerStationId, Inventory shelf) {
        if (!setService.findByInventory(shelf.id()).isEmpty()) return;
        var table = artRepository.findByName(shelf.id(), BEER_TABLE).orElseThrow();
        var bench = artRepository.findByName(shelf.id(), BEER_BENCH).orElseThrow();
        var set = setService.create(
                shelf,
                "Bierzeltgarnitur",
                "Ein **Biertisch** und zwei **Bierbänke**, Platz für sechs Personen. Aufgebaut in "
                        + "wenigen Minuten.",
                10,
                List.of(InventorySetPart.kind(table.id(), 1), InventorySetPart.kind(bench.id(), 2)));
        try {
            pictureService.storeForInventory(partnerStationId, shelf.id(), DemoLendingPictures.set(), 0);
            pictureService.storeForArt(partnerStationId, shelf.id(), table.id(), DemoLendingPictures.table(), 0);
            pictureService.storeForArt(partnerStationId, shelf.id(), bench.id(), DemoLendingPictures.bench(), 0);
            pictureService.storeForSet(partnerStationId, shelf.id(), set.id(), DemoLendingPictures.set(), 0);
        } catch (Exception e) {
            log.warn("Failed to store the pictures of the demo beer tent sets", e);
        }
    }

    /**
     * One piece on the partner's shelf without a kind.
     *
     * @param internalId  what it is called on the label, or {@code null}
     * @param name        what it is
     * @param description what partner stations read about it, in Markdown
     */
    private record Stock(@Nullable String internalId, String name, String description) {}

    /**
     * A kind on the partner's shelf, with the labels of its pieces, which are all called after it.
     *
     * @param name        what it is called
     * @param note        the station's own short note
     * @param description what partner stations read about it, in Markdown
     * @param internalIds the labels of its pieces
     */
    private record Kind(String name, String note, String description, List<String> internalIds) {}

    /** The labels {@code pattern} gives the numbers {@code from} to {@code to}. */
    private static List<String> ids(String pattern, int from, int to) {
        return IntStream.rangeClosed(from, to).mapToObj(pattern::formatted).toList();
    }

    /**
     * An inventory at the partner station, made once, with its kinds and the pieces that have none.
     *
     * <p>Every full station borrows from the same partner, and what the partner keeps is the partner's: made
     * again for the second station it would be a second shelf with the same name, which the database refuses
     * and nobody meant. A shelf of several kinds or loose pieces is mixed, so its pieces are distinguished.
     */
    private Inventory partnerStock(
            int partnerStationId, String name, String description, Glyph glyph, List<Kind> kinds, List<Stock> loose) {
        var existing = inventoryRepository.findByStation(partnerStationId).stream()
                .filter(inventory -> name.equals(inventory.name()))
                .findFirst();
        if (existing.isPresent()) return existing.get();

        boolean homogeneous = kinds.size() <= 1 && loose.isEmpty();
        var inventory =
                inventoryRepository.create(partnerStationId, name, InventoryType.INTERNAL, false, homogeneous, glyph);
        inventoryRepository.setDescription(inventory.id(), description);
        int position = 10;
        for (Kind kind : kinds) {
            var art = artRepository.create(inventory.id(), kind.name(), kind.note(), position, Glyph.NONE);
            artRepository.setDescription(art.id(), kind.description());
            position += 10;
            var pieces = kind.internalIds().stream()
                    .map(label -> inventoryRepository
                            .createItem(inventory.id(), label, kind.name(), null, null)
                            .id())
                    .toList();
            artRepository.setArt(art.id(), pieces);
        }
        for (Stock item : loose) {
            var piece = inventoryRepository.createItem(inventory.id(), item.internalId(), item.name(), null, null);
            inventoryRepository.setItemDescription(piece.id(), item.description());
        }
        return inventory;
    }
}
