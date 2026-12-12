/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.inventory.entity.Glyph;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.inventory.service.InventorySetService;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LoanService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.List;

/**
 * Seeds demo lending requests, chat messages, and inventory blocks between stations.
 */
@Singleton
public class DemoLendingSeeder implements DemoPerStationSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoLendingSeeder.class);

    private final LoanService loans;
    private final FederatedLendingService federatedLending;
    private final InventoryShareService shareService;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final InventorySetService setService;
    private final DemoClock clock;
    private final DemoShelves shelves;

    @Inject
    public DemoLendingSeeder(
            LoanService loans,
            FederatedLendingService federatedLending,
            InventoryShareService shareService,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            InventorySetService setService,
            InventoryPictureService pictureService,
            DemoClock clock) {
        this.clock = clock;
        this.shelves = new DemoShelves(inventoryRepository, artRepository, pictureService);
        this.setService = setService;
        this.loans = loans;
        this.federatedLending = federatedLending;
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
        var partnerFeuerloescher = shelves.shelf(
                partnerStationId,
                "Feuerlöscher",
                "Geprüfte Feuerlöscher für Übungen und Veranstaltungen. Die **Prüfplakette** ist aktuell, "
                        + "benutzte Löscher bitte als benutzt melden.",
                new Glyph("fire-extinguisher", "#dc2626"),
                List.of(
                        new DemoShelves.Kind(
                                "Feuerlöscher ABC 6 kg",
                                "Pulverlöscher für fast alles",
                                "Pulverlöscher der Brandklassen **A, B und C**. Für die Löschübung mit dem "
                                        + "Übungsfeuer geeignet.",
                                DemoShelves.ids("FL-%03d", 1, 4)),
                        new DemoShelves.Kind(
                                "Feuerlöscher CO2 5 kg",
                                "Für Elektrik und Küche",
                                "Kohlendioxidlöscher für **elektrische Anlagen**. Hinterlässt keine Rückstände.",
                                DemoShelves.ids("FL-%03d", 5, 6))),
                List.of());

        var partnerSchlaeuche = shelves.shelf(
                partnerStationId,
                "Schläuche",
                "Gerollte Druckschläuche mit Storz-Kupplungen. Bitte **gereinigt und trocken** zurückgeben.",
                Glyph.of("boxes-stacked", "#b91c1c"),
                List.of(
                        new DemoShelves.Kind(
                                "B-Schlauch 20 m",
                                "Für die Versorgung",
                                "Für die **Wasserversorgung** vom Hydranten oder von der Pumpe.",
                                DemoShelves.ids("S-%03d", 1, 6)),
                        new DemoShelves.Kind(
                                "C-Schlauch 15 m",
                                "Für den Angriff",
                                "Für den **Löschangriff**, leicht genug für die Jugend.",
                                DemoShelves.ids("S-%03d", 7, 12))),
                List.of());

        var partnerZelte = shelves.shelf(
                partnerStationId,
                "Zelte",
                "Zelte für Zeltlager und Feste. Heringe und Abspannleinen liegen in der Tasche bei.",
                new Glyph("tent", "#15803d"),
                List.of(
                        new DemoShelves.Kind(
                                "Mannschaftszelt 6x4 m",
                                "Für acht Feldbetten",
                                "Großes Schlafzelt für **acht Feldbetten**. Zum Aufbau braucht es vier Personen.",
                                DemoShelves.ids("Z-%03d", 1, 2)),
                        new DemoShelves.Kind(
                                "Faltzelt 3x3 m",
                                "In zwei Minuten aufgebaut",
                                "Pavillon mit Scherengestell, in **zwei Minuten** aufgebaut. Seitenwände auf Anfrage.",
                                DemoShelves.ids("Z-%03d", 3, 5))),
                List.of());

        var partnerFunk = shelves.shelf(
                partnerStationId,
                "Funkgeräte",
                "Handfunkgeräte für Übungen und Veranstaltungen, **geladen** und mit Ladeschale.",
                new Glyph("walkie-talkie", "#7c3aed"),
                List.of(
                        new DemoShelves.Kind(
                                "Motorola DP4401",
                                "Mit Display und Notruftaste",
                                "Digitales Handfunkgerät mit **Display** und **Notruftaste**.",
                                DemoShelves.ids("FU-%02d", 1, 6)),
                        new DemoShelves.Kind(
                                "Hytera PD485",
                                "Leicht und robust, für die Jugend",
                                "Leichtes und robustes Gerät, gut für die **Jugendfeuerwehr**.",
                                DemoShelves.ids("FU-%02d", 7, 14)),
                        new DemoShelves.Kind(
                                "Mehrfachladestation",
                                "Lädt sechs Geräte zugleich",
                                "Lädt **sechs Geräte** zugleich. Netzteil liegt bei.",
                                DemoShelves.ids("LS-%02d", 1, 3))),
                List.of(new DemoShelves.Stock(
                        "FK-01",
                        "Funkkoffer mit Headsets",
                        "Koffer mit **sechs Headsets** und Sprechtasten, passend zu den Motorola-Geräten.")));

        var partnerGarnituren = shelves.shelf(
                partnerStationId,
                "Bierzeltgarnituren",
                "Tische und Bänke für Feste. Am einfachsten als **Garnitur** ausleihen: ein Tisch und zwei Bänke.",
                new Glyph("chair", "#a16207"),
                List.of(
                        new DemoShelves.Kind(
                                DemoShelves.BEER_TABLE,
                                "220 x 50 cm",
                                "Klapptisch, **220 x 50 cm**, mit Holzplatte.",
                                DemoShelves.ids("BG-T%02d", 1, 6)),
                        new DemoShelves.Kind(
                                DemoShelves.BEER_BENCH,
                                "220 cm, für drei Personen",
                                "Klappbank, **220 cm** lang, für drei Personen.",
                                DemoShelves.ids("BG-B%02d", 1, 12))),
                List.of());
        beerTentSets(partnerStationId, partnerGarnituren);

        var partnerStrom = shelves.shelf(
                partnerStationId,
                "Strom und Licht",
                "Beleuchtung und Stromversorgung für Einsatzstellen und Feste.",
                new Glyph("bolt", "#ca8a04"),
                List.of(
                        new DemoShelves.Kind(
                                "LED-Flutlicht",
                                "Auf Stativ, 50 W",
                                "LED-Strahler mit **50 W** auf ausziehbarem Stativ.",
                                DemoShelves.ids("L-%02d", 1, 4)),
                        new DemoShelves.Kind(
                                "Kabeltrommel 25 m",
                                "Mit drei Steckdosen",
                                "Kabeltrommel mit **25 m** Leitung und drei Schutzkontaktsteckdosen.",
                                DemoShelves.ids("KT-%02d", 1, 4))),
                List.of(
                        new DemoShelves.Stock(
                                "SE-01",
                                "Stromerzeuger 2,8 kVA",
                                "Tragbarer Stromerzeuger mit **2,8 kVA**. Wird **vollgetankt** übergeben und so zurückerwartet.")));

        var partnerSpiele = shelves.shelf(
                partnerStationId,
                "Spiele",
                "Spiele für Zeltlager, Sommerfest und Jugendabend.",
                new Glyph("dice", "#db2777"),
                List.of(),
                List.of(
                        new DemoShelves.Stock(
                                null, "Kubb", "Wurfspiel aus Holz für **zwei Mannschaften**, draußen auf Rasen."),
                        new DemoShelves.Stock(
                                null,
                                "Riesen-Jenga",
                                "Holzturm aus **54 großen Klötzen**, wächst auf über einen Meter."),
                        new DemoShelves.Stock(null, "Leitergolf", "Zwei Leitern und sechs Bolas, für draußen."),
                        new DemoShelves.Stock(
                                null,
                                "Activity",
                                "Brettspiel zum Erklären, Zeichnen und Vormachen, ab **vier Personen**."),
                        new DemoShelves.Stock(
                                null,
                                "Tischkicker",
                                "Standkicker in Turniergröße. Zum Transport braucht es **zwei Personen**."),
                        new DemoShelves.Stock(
                                null, "Wikingerschach", "Wurfspiel mit König und zehn Kubbs, im Stoffbeutel.")));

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

        var approvedRequest = federatedLending.createRequest(
                stationId, partnerStationId, today.plusDays(7), today.plusDays(14), createdBy, null, null, "");
        loans.addRequestItem(approvedRequest.id(), partnerFeuerloescher.id(), null, null, 2, null);
        loans.approveRequest(approvedRequest.id(), partnerStationId);

        loans.sendMessage(
                approvedRequest.id(),
                stationId,
                createdBy,
                "Admin",
                "Wir benötigen 2 Feuerlöscher für unsere Übung nächste Woche.");
        loans.sendMessage(
                approvedRequest.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Kein Problem, die stehen bereit. Können ab Montag abgeholt werden.");

        var requestedRequest = federatedLending.createRequest(
                stationId, partnerStationId, today.plusDays(21), today.plusDays(28), createdBy, null, null, "");
        loans.addRequestItem(requestedRequest.id(), partnerSchlaeuche.id(), null, null, 3, null);

        loans.sendMessage(
                requestedRequest.id(),
                stationId,
                createdBy,
                "Admin",
                "Für den Kreiswettbewerb bräuchten wir 3 zusätzliche Schläuche.");

        var returnedRequest = federatedLending.createRequest(
                stationId, partnerStationId, today.minusDays(30), today.minusDays(23), createdBy, null, null, "");
        loans.addRequestItem(returnedRequest.id(), partnerZelte.id(), null, null, 1, null);
        loans.approveRequest(returnedRequest.id(), partnerStationId);
        loans.markLent(returnedRequest.id(), partnerStationId);
        loans.markReturned(returnedRequest.id(), partnerStationId);

        loans.sendMessage(
                returnedRequest.id(),
                stationId,
                createdBy,
                "Admin",
                "Danke für das Zelt! War super für unser Zeltlager.");
        loans.sendMessage(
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

        var lentRequest = federatedLending.createRequest(
                partnerStationId, stationId, today.minusDays(3), today.plusDays(4), createdBy, null, null, "");
        loans.addRequestItem(lentRequest.id(), walkieTalkies.id(), wt1.id(), null, 1, null);
        loans.addRequestItem(lentRequest.id(), walkieTalkies.id(), wt2.id(), null, 1, null);
        loans.approveRequest(lentRequest.id(), stationId);
        loans.markLent(lentRequest.id(), stationId);

        loans.sendMessage(
                lentRequest.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Könnten wir uns 2 Funkgeräte für unser Wochenende ausleihen?");
        loans.sendMessage(lentRequest.id(), stationId, createdBy, "Admin", "Klar, kommt sie einfach abholen.");

        var incomingPending = federatedLending.createRequest(
                partnerStationId, stationId, today.plusDays(14), today.plusDays(16), createdBy, null, null, "");
        loans.addRequestItem(incomingPending.id(), walkieTalkies.id(), null, null, 3, null);

        loans.sendMessage(
                incomingPending.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Für unsere Übung am übernächsten Wochenende bräuchten wir 3 Funkgeräte.");

        var aboutToLend = federatedLending.createRequest(
                partnerStationId, stationId, today.plusDays(1), today.plusDays(5), createdBy, null, null, "");
        loans.addRequestItem(aboutToLend.id(), walkieTalkies.id(), null, null, 2, null);
        loans.approveRequest(aboutToLend.id(), stationId);

        loans.sendMessage(
                aboutToLend.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Wir bräuchten 2 Funkgeräte für die Übung am Wochenende.");
        loans.sendMessage(aboutToLend.id(), stationId, createdBy, "Admin", "Geht klar, könnt ihr morgen abholen.");

        var overdueRequest = federatedLending.createRequest(
                partnerStationId, stationId, today.minusDays(14), today.minusDays(7), createdBy, null, null, "");
        loans.addRequestItem(overdueRequest.id(), walkieTalkies.id(), null, null, 1, null);
        loans.approveRequest(overdueRequest.id(), stationId);
        loans.markLent(overdueRequest.id(), stationId);

        loans.sendMessage(
                overdueRequest.id(),
                partnerStationId,
                partnerMemberId,
                "Partner Manager",
                "Können wir ein Funkgerät für die Übung letzte Woche ausleihen?");
        loans.sendMessage(overdueRequest.id(), stationId, createdBy, "Admin", "Klar, nehmt eins mit.");

        loans.createBlock(
                partnerStationId,
                new LoanService.BlockTarget(null, null, List.of(), null),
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
        var table = shelves.tables(shelf);
        var bench = shelves.benches(shelf);
        var set = setService.create(
                shelf,
                "Bierzeltgarnitur",
                "Ein **Biertisch** und zwei **Bierbänke**, Platz für sechs Personen. Aufgebaut in "
                        + "wenigen Minuten.",
                10,
                List.of(InventorySetPart.kind(table.id(), 1), InventorySetPart.kind(bench.id(), 2)));
        shelves.beerPictures(partnerStationId, shelf, set.id());
    }
}
