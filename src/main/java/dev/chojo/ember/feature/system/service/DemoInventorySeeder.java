/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.inventory.entity.CheckResult;
import dev.chojo.ember.feature.inventory.entity.FieldConfig;
import dev.chojo.ember.feature.inventory.entity.Glyph;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryContainer;
import dev.chojo.ember.feature.inventory.entity.InventoryContainerKind;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryCheckRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryTagRepository;
import dev.chojo.ember.feature.inventory.service.InventoryContainerService;
import dev.chojo.ember.feature.inventory.service.InventoryFieldDefinitionService;
import dev.chojo.ember.feature.inventory.service.ItemCustodyService;
import dev.chojo.ember.feature.inventory.service.ItemDefectService;
import dev.chojo.ember.feature.inventory.service.ItemMovementService;
import dev.chojo.ember.feature.inventory.service.ProcurementService;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

/**
 * Seeder for demo inventory items, assignments, history, inventory checks, exchange requests
 * and procurements. The stages run in one step because each consumes the items the previous
 * one assigned.
 */
@Singleton
public class DemoInventorySeeder implements DemoPerStationSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoInventorySeeder.class);
    private static final List<String> EXCHANGE_REASONS = List.of(
            "Zu klein geworden",
            "Beschädigt",
            "Verschlissen",
            "Falsche Größe erhalten",
            "Verloren und brauche Ersatz",
            "Riss im Material",
            "Reißverschluss defekt");

    private static final List<String> DAMAGE_NOTES =
            List.of("Ärmel aufgerissen", "Reißverschluss klemmt", "Riemen gerissen", "Sohle löst sich", "Naht offen");

    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final InventoryTagRepository tagRepository;
    private final InventoryCheckRepository inventoryCheckRepository;
    private final AccountRepository accountRepository;
    private final InventoryContainerService containerService;
    private final InventoryFieldDefinitionService fieldDefinitionService;
    private final ItemMovementService movementService;
    private final ProcurementService procurementService;
    private final ItemCustodyService custodyService;
    private final ItemDefectService defectService;

    @Inject
    public DemoInventorySeeder(
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            InventoryTagRepository tagRepository,
            InventoryCheckRepository inventoryCheckRepository,
            AccountRepository accountRepository,
            InventoryContainerService containerService,
            InventoryFieldDefinitionService fieldDefinitionService,
            ItemMovementService movementService,
            ProcurementService procurementService,
            ItemCustodyService custodyService,
            ItemDefectService defectService) {
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.tagRepository = tagRepository;
        this.inventoryCheckRepository = inventoryCheckRepository;
        this.accountRepository = accountRepository;
        this.containerService = containerService;
        this.fieldDefinitionService = fieldDefinitionService;
        this.movementService = movementService;
        this.procurementService = procurementService;
        this.custodyService = custodyService;
        this.defectService = defectService;
    }

    @Override
    public int order() {
        return MODULES;
    }

    @Override
    public void seedStation(DemoRunContext run, DemoStationContext station) {
        var members = station.members();
        var rng = new Random(42_002);
        seedInventory(
                station.stationId(),
                rng,
                members.anfaenger(),
                members.fortgeschritten(),
                members.groupAnfaenger().id(),
                members.groupFortgeschritten().id());
        seedInventoryChecks(
                station.stationId(), rng, members.betreuer(), members.anfaenger(), members.fortgeschritten());
        seedExchanges(station.stationId(), rng, members.anfaenger(), members.fortgeschritten(), members.betreuer());
        seedPlannedHandOuts(station.stationId(), rng, members.anfaenger());
        seedDamaged(station.stationId(), rng, members.fortgeschritten(), members.betreuer());
        seedProcurements(station.stationId(), members.anfaenger(), members.fortgeschritten());
    }

    /**
     * Creates exchange requests for randomly picked assigned items, walking a portion of them one step
     * on so the queue shows chains at more than one stage. A piece the checks reported missing is passed
     * over: a missing piece is swapped through a loss report, and its ordinary chain cannot move it.
     */
    private void seedExchanges(
            int stationId,
            Random rng,
            List<StationMember> anfaengerMembers,
            List<StationMember> fortgeschrittenMembers,
            List<StationMember> betreuerMembers) {
        var allKids = new ArrayList<>(anfaengerMembers);
        allKids.addAll(fortgeschrittenMembers);
        int exchangeCount = 0;
        for (var kid : allKids) {
            if (rng.nextInt(5) == 0) continue;
            var memberItems = inventoryRepository.findItemsByMember(kid.id()).stream()
                    .filter(candidate -> candidate.lostAt() == null)
                    .toList();
            if (memberItems.isEmpty()) continue;
            var item = memberItems.get(rng.nextInt(memberItems.size()));
            var reason = EXCHANGE_REASONS.get(rng.nextInt(EXCHANGE_REASONS.size()));
            Integer currentSizeId = item.sizeId();
            Integer newSizeId = currentSizeId;
            var sizes = currentSizeId != null
                    ? inventoryRepository.findSizes(item.inventoryId())
                    : List.<InventorySize>of();
            int currentIdx = -1;
            for (int si = 0; si < sizes.size(); si++) {
                if (currentSizeId != null && sizes.get(si).id() == currentSizeId) {
                    currentIdx = si;
                    break;
                }
            }
            switch (reason) {
                case "Zu klein geworden" -> {
                    if (currentIdx >= 0 && currentIdx < sizes.size() - 1) {
                        newSizeId = sizes.get(currentIdx + 1).id();
                    } else {
                        reason = "Beschädigt";
                    }
                }
                case "Beschädigt",
                        "Verschlissen",
                        "Riss im Material",
                        "Reißverschluss defekt",
                        "Verloren und brauche Ersatz" -> {}
                case "Falsche Größe erhalten" -> {
                    if (sizes.size() > 1 && currentIdx >= 0) {
                        int offset = rng.nextBoolean() && currentIdx > 0 ? -1 : 1;
                        int newIdx = Math.clamp(currentIdx + offset, 0, sizes.size() - 1);
                        if (newIdx == currentIdx) {
                            newIdx = currentIdx > 0 ? currentIdx - 1 : currentIdx + 1;
                        }
                        newSizeId = sizes.get(newIdx).id();
                    }
                }
                default -> {}
            }
            var exchange = movementService.create(
                    stationId,
                    MovementPurpose.EXCHANGE,
                    kid.id(),
                    "Demo User",
                    item.id(),
                    item.inventoryId(),
                    item.sizeId(),
                    newSizeId,
                    reason,
                    new ItemMovementService.Actor(kid.id(), true),
                    null);
            if (rng.nextInt(5) > 1) {
                var team = betreuerMembers.get(rng.nextInt(betreuerMembers.size()));
                movementService.acknowledge(
                        exchange.id(),
                        exchange.currentStepId(),
                        new ItemMovementService.Actor(team.id(), true),
                        "In Bearbeitung",
                        null);
            }
            exchangeCount++;
        }
        log.info("Demo: Created {} exchange requests", exchangeCount);
    }

    /**
     * Promises a few pieces to members without handing them over, so the queue holds hand-outs beside
     * the swaps and the shelf shows what is already spoken for.
     */
    private void seedPlannedHandOuts(int stationId, Random rng, List<StationMember> anfaengerMembers) {
        var spokenFor = new HashSet<Integer>();
        for (var movement : movementService.findByStation(stationId)) {
            if (movement.state().closed()) continue;
            if (movement.outgoingItemId() != null) spokenFor.add(movement.outgoingItemId());
            if (movement.incomingItemId() != null) spokenFor.add(movement.incomingItemId());
        }

        var shelf = inventoryRepository.findByStation(stationId).stream()
                .filter(inv -> inv.inventoryType() == InventoryType.INTERNAL)
                .flatMap(inv -> inventoryRepository.findItems(inv.id()).stream())
                .filter(item -> item.assignedTo() == null && item.lostAt() == null && !item.damaged())
                .filter(item -> !spokenFor.contains(item.id()))
                .filter(item -> custodyService
                        .whyNotFreeToActOn(item.id(), ItemCustodyService.Allowance.NONE)
                        .isEmpty())
                .toList();
        if (shelf.isEmpty()) return;

        int planned = 0;
        for (var kid : anfaengerMembers) {
            if (planned >= 3) break;
            if (rng.nextInt(3) != 0) continue;
            var piece = shelf.get(rng.nextInt(shelf.size()));
            if (!spokenFor.add(piece.id())) continue;
            movementService.create(
                    stationId,
                    MovementPurpose.ISSUE,
                    kid.id(),
                    "Demo User",
                    null,
                    piece.inventoryId(),
                    null,
                    piece.sizeId(),
                    "Ausgabe beim nächsten Dienst",
                    new ItemMovementService.Actor(kid.id(), true),
                    piece.id());
            planned++;
        }
        log.info("Demo: Planned {} hand-out(s)", planned);
    }

    private boolean freeToReplace(int itemId) {
        return custodyService
                .whyNotFreeToActOn(itemId, ItemCustodyService.Allowance.THE_LOSS_ITSELF)
                .isEmpty();
    }

    /**
     * Marks a few pieces damaged so the damaged list has something to show: two that members hold, which
     * start a swap where the inventory allows one, and three on the shelf. Of the shelf pieces still free to be
     * replaced, one gets a planned replacement and another an ordered one, so both marks appear on the list.
     */
    private void seedDamaged(
            int stationId, Random rng, List<StationMember> holders, List<StationMember> betreuerMembers) {
        if (betreuerMembers.isEmpty()) return;
        int markedBy = betreuerMembers.getFirst().id();

        int held = 0;
        for (var holder : holders) {
            if (held >= 2) break;
            var pieces = inventoryRepository.findItemsByMember(holder.id()).stream()
                    .filter(item -> item.lostAt() == null && !item.damaged())
                    .filter(item -> !movementService.isOnAMovement(item.id()))
                    .toList();
            if (pieces.isEmpty()) continue;
            var piece = pieces.get(rng.nextInt(pieces.size()));
            defectService.markDamaged(stationId, markedBy, piece.id(), DAMAGE_NOTES.get(held));
            held++;
        }

        var shelf = inventoryRepository.findByStation(stationId).stream()
                .filter(inv -> inv.inventoryType() == InventoryType.INTERNAL && inv.homogeneous())
                .flatMap(inv -> inventoryRepository.findStock(inv.id()).stream())
                .filter(item -> item.lostAt() == null && !item.damaged())
                .filter(item -> freeToReplace(item.id()))
                .toList();
        int onShelf = Math.min(3, shelf.size());
        int replaced = 0;
        for (int index = 0; index < onShelf; index++) {
            var piece = shelf.get(index * shelf.size() / onShelf);
            defectService.markDamaged(stationId, markedBy, piece.id(), DAMAGE_NOTES.get(2 + index));
            if (replaced >= 2 || !freeToReplace(piece.id())) continue;
            var replacement = procurementService.create(
                    stationId,
                    piece.inventoryId(),
                    null,
                    piece.sizeId(),
                    "Ersatz für " + piece.name(),
                    null,
                    piece.id());
            if (replaced == 1) procurementService.setOrdered(replacement.id(), markedBy);
            replaced++;
        }
        log.info("Demo: Marked {} held and {} stocked pieces damaged", held, onShelf);
    }

    /**
     * Requests replacements for a lost pair of gloves and for every member still missing a sports
     * bag, so the procurement list has both single and bulk demand.
     */
    private void seedProcurements(
            int stationId, List<StationMember> anfaengerMembers, List<StationMember> fortgeschrittenMembers) {
        var inventories = inventoryRepository.findByStation(stationId);
        if (!inventories.isEmpty()) {
            var handschuheInv = inventories.stream()
                    .filter(i -> "Handschuhe".equals(i.name()))
                    .findFirst();
            if (handschuheInv.isPresent()) {
                var sizes = inventoryRepository.findSizes(handschuheInv.get().id());
                procurementService.create(
                        stationId,
                        handschuheInv.get().id(),
                        anfaengerMembers.get(2).id(),
                        sizes.isEmpty() ? null : sizes.get(2 % sizes.size()).id(),
                        "Handschuhe verloren",
                        stationsOwnWhereMixed(handschuheInv.get()));
            }
        }
        var sporttascheInv =
                inventories.stream().filter(i -> "Sporttasche".equals(i.name())).findFirst();
        if (sporttascheInv.isPresent()) {
            var allKids = new ArrayList<>(anfaengerMembers);
            allKids.addAll(fortgeschrittenMembers);
            for (var kid : allKids) {
                var items = inventoryRepository.findItemsByMember(kid.id());
                boolean hasSporttasche = items.stream()
                        .anyMatch(i -> i.inventoryId() == sporttascheInv.get().id());
                if (!hasSporttasche) {
                    procurementService.create(
                            stationId,
                            sporttascheInv.get().id(),
                            kid.id(),
                            null,
                            "Sporttasche fehlt",
                            stationsOwnWhereMixed(sporttascheInv.get()));
                }
            }
        }
        log.info("Demo: Created procurements");
    }

    /** The owner a demo order names: the station's own piece in a mixed inventory, the type's elsewhere. */
    private static @Nullable ItemOwner stationsOwnWhereMixed(Inventory inventory) {
        return inventory.inventoryType() == InventoryType.MIXED ? ItemOwner.STATION : null;
    }

    /**
     * Seeds the clothing inventories with their sizes and group requirements and kits every kid out.
     *
     * <p>About three in ten kids go without a sports bag, so the procurements have something to order,
     * and about four in ten station items get a history of one to three earlier holders.
     */
    public void seedInventory(
            int stationId,
            Random rng,
            List<StationMember> anfaenger,
            List<StationMember> fortgeschritten,
            int anfaengerGroupId,
            int fortgeschrittenGroupId) {
        var kleidungSizes = List.of("140", "146", "152", "158", "164", "170", "176", "182");
        var parkaSizes = List.of("XXXXS", "XXXS", "XXS", "XS", "S", "M", "L");
        var handschuhSizes = List.of("4", "5", "6", "7", "8", "9", "10");
        var stiefelSizes = List.of("34", "35", "36", "37", "38", "39", "40", "41", "42", "43");
        var tshirtSizes = List.of("128", "140", "152", "164", "176");

        var helm = inventoryRepository.create(
                stationId, "Helm", InventoryType.MIXED, false, true, Glyph.of("helmet-safety", "#2563eb"));

        var blouson = inventoryRepository.create(
                stationId, "Blouson", InventoryType.EXTERNAL, true, true, Glyph.of("shirt", "#1d4ed8"));
        for (int i = 0; i < kleidungSizes.size(); i++)
            inventoryRepository.createSize(blouson.id(), kleidungSizes.get(i), i, "");

        var parka = inventoryRepository.create(
                stationId, "Parka", InventoryType.EXTERNAL, true, true, Glyph.of("vest", "#0f766e"));
        for (int i = 0; i < parkaSizes.size(); i++)
            inventoryRepository.createSize(parka.id(), parkaSizes.get(i), i, "");

        var latzhose = inventoryRepository.create(
                stationId, "Latzhose", InventoryType.EXTERNAL, true, true, Glyph.of("vest-patches", "#7c3aed"));
        for (int i = 0; i < kleidungSizes.size(); i++)
            inventoryRepository.createSize(latzhose.id(), kleidungSizes.get(i), i, "");

        var handschuhe = inventoryRepository.create(
                stationId, "Handschuhe", InventoryType.MIXED, true, true, Glyph.of("mitten", "#b45309"));
        for (int i = 0; i < handschuhSizes.size(); i++)
            inventoryRepository.createSize(handschuhe.id(), handschuhSizes.get(i), i, "");

        var stiefel = inventoryRepository.create(
                stationId, "Stiefel", InventoryType.INTERNAL, true, true, Glyph.of("shoe-prints", "#78350f"));
        for (int i = 0; i < stiefelSizes.size(); i++)
            inventoryRepository.createSize(stiefel.id(), stiefelSizes.get(i), i, "");

        var sporttasche = inventoryRepository.create(
                stationId, "Sporttasche", InventoryType.INTERNAL, false, true, Glyph.of("bag-shopping", "#be123c"));

        var tshirt = inventoryRepository.create(
                stationId, "T-Shirt", InventoryType.INTERNAL, true, true, Glyph.of("shirt", "#16a34a"));
        for (int i = 0; i < tshirtSizes.size(); i++)
            inventoryRepository.createSize(tshirt.id(), tshirtSizes.get(i), i, "");

        var gemeindematerial = inventoryRepository.create(
                stationId, "Gemeindematerial", InventoryType.EXTERNAL, false, false, Glyph.of("warehouse", "#475569"));
        seedGemeindematerial(stationId, gemeindematerial.id());

        for (int groupId : List.of(anfaengerGroupId, fortgeschrittenGroupId)) {
            inventoryRepository.createRequirement(helm.id(), null, groupId, null, 1);
            inventoryRepository.createRequirement(blouson.id(), null, groupId, null, 1);
            inventoryRepository.createRequirement(parka.id(), null, groupId, null, 1);
            inventoryRepository.createRequirement(latzhose.id(), null, groupId, null, 1);
            inventoryRepository.createRequirement(handschuhe.id(), null, groupId, null, 1);
            inventoryRepository.createRequirement(stiefel.id(), null, groupId, null, 1);
            inventoryRepository.createRequirement(sporttasche.id(), null, groupId, null, 1);
            inventoryRepository.createRequirement(tshirt.id(), null, groupId, null, 2);
        }

        var allKids = new ArrayList<>(anfaenger);
        allKids.addAll(fortgeschritten);

        int itemCounter = 1;
        var blousonSizeList = inventoryRepository.findSizes(blouson.id());
        var parkaSizeList = inventoryRepository.findSizes(parka.id());
        var latzhoseSizeList = inventoryRepository.findSizes(latzhose.id());
        var handschuheSizeList = inventoryRepository.findSizes(handschuhe.id());
        var stiefelSizeList = inventoryRepository.findSizes(stiefel.id());
        var tshirtSizeList = inventoryRepository.findSizes(tshirt.id());

        for (var member : allKids) {
            int idx = allKids.indexOf(member);

            var helmItem = inventoryRepository.createItem(
                    helm.id(),
                    "H-" + String.format("%03d", itemCounter++),
                    "Helm",
                    null,
                    null,
                    ItemOwner.STATION,
                    null);
            custodyService.assignToMember(helmItem.id(), member.id(), "");

            var blousonItem = inventoryRepository.createItem(
                    blouson.id(),
                    "BL-" + String.format("%03d", itemCounter++),
                    "Blouson",
                    blousonSizeList.get(idx % blousonSizeList.size()).id(),
                    null,
                    ItemOwner.CLUSTER,
                    null);
            custodyService.assignToMember(blousonItem.id(), member.id(), "");

            var parkaItem = inventoryRepository.createItem(
                    parka.id(),
                    "PA-" + String.format("%03d", itemCounter++),
                    "Parka",
                    parkaSizeList.get(idx % parkaSizeList.size()).id(),
                    null,
                    ItemOwner.CLUSTER,
                    null);
            custodyService.assignToMember(parkaItem.id(), member.id(), "");

            var latzItem = inventoryRepository.createItem(
                    latzhose.id(),
                    "LH-" + String.format("%03d", itemCounter++),
                    "Latzhose",
                    latzhoseSizeList.get(idx % latzhoseSizeList.size()).id(),
                    null,
                    ItemOwner.CLUSTER,
                    null);
            custodyService.assignToMember(latzItem.id(), member.id(), "");

            var handschuhItem = inventoryRepository.createItem(
                    handschuhe.id(),
                    "HS-" + String.format("%03d", itemCounter++),
                    "Handschuhe",
                    handschuheSizeList.get(idx % handschuheSizeList.size()).id(),
                    null,
                    ItemOwner.STATION,
                    null);
            custodyService.assignToMember(handschuhItem.id(), member.id(), "");

            var stiefelItem = inventoryRepository.createItem(
                    stiefel.id(),
                    "ST-" + String.format("%03d", itemCounter++),
                    "Stiefel",
                    stiefelSizeList.get(idx % stiefelSizeList.size()).id(),
                    null,
                    ItemOwner.STATION,
                    null);
            custodyService.assignToMember(stiefelItem.id(), member.id(), "");

            for (int t = 0; t < 2; t++) {
                var tshirtItem = inventoryRepository.createItem(
                        tshirt.id(),
                        "TS-" + String.format("%03d", itemCounter++),
                        "T-Shirt",
                        tshirtSizeList.get(idx % tshirtSizeList.size()).id(),
                        null,
                        ItemOwner.STATION,
                        null);
                custodyService.assignToMember(tshirtItem.id(), member.id(), "");
            }

            if (rng.nextInt(10) < 7) {
                var tasche = inventoryRepository.createItem(
                        sporttasche.id(),
                        "SP-" + String.format("%03d", itemCounter++),
                        "Sporttasche",
                        null,
                        null,
                        ItemOwner.STATION,
                        null);
                custodyService.assignToMember(tasche.id(), member.id(), "");
            }
        }

        for (int i = 0; i < 5; i++) {
            inventoryRepository.createItem(
                    helm.id(),
                    "H-" + String.format("%03d", itemCounter++),
                    "Helm Ersatz",
                    null,
                    null,
                    ItemOwner.STATION,
                    null);
        }
        for (int i = 0; i < 3; i++) {
            inventoryRepository.createItem(
                    sporttasche.id(),
                    "SP-" + String.format("%03d", itemCounter++),
                    "Sporttasche Ersatz",
                    null,
                    null,
                    ItemOwner.STATION,
                    null);
        }

        var handschuhSizeListOwned = inventoryRepository.findSizes(handschuhe.id());
        for (var size : handschuhSizeListOwned) {
            var kid = allKids.get(rng.nextInt(allKids.size()));
            var ownedGlove = inventoryRepository.createItem(
                    handschuhe.id(),
                    "HS-" + String.format("%03d", itemCounter++),
                    "Handschuhe (Kreisverband) " + size.label(),
                    size.id(),
                    null,
                    ItemOwner.CLUSTER,
                    null);
            custodyService.assignToMember(ownedGlove.id(), kid.id(), "");
        }

        var internalInventoryIds = List.of(helm.id(), stiefel.id(), sporttasche.id(), handschuhe.id());
        var allInternalItems = new ArrayList<InventoryItem>();
        for (int invId : internalInventoryIds) {
            allInternalItems.addAll(inventoryRepository.findItems(invId));
        }

        int historyCount = 0;
        for (var item : allInternalItems) {
            Integer holder = item.assignedTo();
            if (holder == null) continue;
            if (rng.nextInt(10) < 6) continue;

            int prevOwnerCount = 1 + rng.nextInt(3);
            Instant cursor = Instant.now().minus(Duration.ofDays(365 + rng.nextInt(730)));

            for (int h = 0; h < prevOwnerCount; h++) {
                var prevOwner = allKids.get(rng.nextInt(allKids.size()));
                Integer prevAccountId = prevOwner.accountId();
                var prevAccount = prevAccountId == null
                        ? null
                        : accountRepository.findById(prevAccountId).orElse(null);
                String prevName =
                        prevAccount != null ? NameParts.of(prevAccount).called() : "#" + prevOwner.id();

                Instant givenOut = cursor;
                cursor = cursor.plus(Duration.ofDays(30 + rng.nextInt(180)));
                Instant returned = cursor;
                cursor = cursor.plus(Duration.ofDays(1 + rng.nextInt(14)));

                inventoryRepository.createHistoryWithDates(item.id(), prevOwner.id(), prevName, givenOut, returned);
                historyCount++;
            }

            var currentAccount = accountRepository
                    .findById(allKids.stream()
                            .filter(m -> m.id() == holder)
                            .findFirst()
                            .map(StationMember::accountId)
                            .orElse(0))
                    .orElse(null);
            String currentName =
                    currentAccount != null ? NameParts.of(currentAccount).called() : "#" + holder;
            inventoryRepository.createHistoryWithDates(item.id(), holder, currentName, cursor, null);
            historyCount++;
        }

        seedStorageContainers(stationId, rng, helm, stiefel, sporttasche, blouson, parka, latzhose);
        seedCustomFields(stiefel.id(), helm.id());
        seedFurtherInventories(stationId);

        log.info("Demo: Created {} inventory items with {} history entries", itemCounter - 1, historyCount);
    }

    /**
     * The everyday inventories a station keeps beside its uniform shelves.
     *
     * <p>The radios are the collection worth looking at: six of the blue kind, whose pieces need no
     * names of their own, and a case nobody gave a kind to, which is the ordinary state of most
     * pieces and the state every screen has to read without complaining.
     */
    private void seedFurtherInventories(int stationId) {
        var spiele = inventoryRepository.create(
                stationId, "Spiele", InventoryType.INTERNAL, false, false, Glyph.of("dice", "#db2777"));
        inventoryRepository.createItem(spiele.id(), null, "Die Siedler von Catan", null, null);
        inventoryRepository.createItem(spiele.id(), null, "Uno", null, null);
        inventoryRepository.createItem(spiele.id(), null, "Twister", null, null);

        var sonstiges = inventoryRepository.create(
                stationId, "Sonstiges", InventoryType.INTERNAL, false, false, Glyph.of("box-open", "#64748b"));
        inventoryRepository.createItem(sonstiges.id(), null, "Laminiergerät", null, null);
        inventoryRepository.createItem(sonstiges.id(), null, "Playmobil-Feuerwehrauto", null, null);
        inventoryRepository.createItem(sonstiges.id(), null, "Ladestation", null, null);
        inventoryRepository.createItem(sonstiges.id(), null, "Antenne", null, null);

        var funk = inventoryRepository.create(
                stationId, "Handfunkgeräte", InventoryType.INTERNAL, false, false, new Glyph("radio", "#0f766e"));
        var blau = artRepository.create(funk.id(), "Funkgerät blau", "Kanal 1 bis 4", 10, new Glyph(null, "#2563eb"));
        for (int i = 1; i <= 6; i++) {
            inventoryRepository.createItem(
                    funk.id(), "FUNK-B%02d".formatted(i), "Funkgerät blau", null, blau.id(), null, null, null);
        }
        inventoryRepository.createItem(funk.id(), "FUNK-K01", "Koffer", null, null);

        log.info("Demo: Created 3 further inventories in station {}", stationId);
    }

    private void seedStorageContainers(
            int stationId,
            Random rng,
            Inventory helm,
            Inventory stiefel,
            Inventory sporttasche,
            Inventory blouson,
            Inventory parka,
            Inventory latzhose) {
        containerService.seedDefaultKinds(stationId);

        var kinds = containerService.listKinds(stationId);
        Function<String, Integer> kindIdOf = key -> kinds.stream()
                .filter(k -> k.key().equals(key))
                .findFirst()
                .map(InventoryContainerKind::id)
                .orElse(null);

        InventoryContainer geraeteraum = containerService.create(
                stationId,
                null,
                "GR-1",
                "Geräteraum",
                kindIdOf.apply("equipment_room"),
                "Hauptgeräteraum der Wache",
                null);
        InventoryContainer helmregal = containerService.create(
                stationId,
                geraeteraum.id(),
                "GR-1-H",
                "Helmregal",
                kindIdOf.apply("shelf"),
                "Einsatzhelme & Kopfschutz",
                null);
        InventoryContainer stiefelregal = containerService.create(
                stationId,
                geraeteraum.id(),
                "GR-1-S",
                "Stiefelregal",
                kindIdOf.apply("shelf"),
                "Einsatzstiefel der Mannschaft",
                null);
        InventoryContainer helmkisteEinsatz = containerService.create(
                stationId,
                helmregal.id(),
                "GR-1-H-K1",
                "Helmkiste Einsatz",
                kindIdOf.apply("gear_box"),
                "Tagesbestand",
                null);
        InventoryContainer helmkisteReserve = containerService.create(
                stationId,
                helmregal.id(),
                "GR-1-H-K2",
                "Helmkiste Reserve",
                kindIdOf.apply("gear_box"),
                "Reservebestand",
                null);
        InventoryContainer stiefelkiste = containerService.create(
                stationId,
                stiefelregal.id(),
                "GR-1-S-K1",
                "Stiefelkiste",
                kindIdOf.apply("gear_box"),
                "Einsatzstiefel",
                null);

        InventoryContainer umkleide = containerService.create(
                stationId,
                null,
                "UM-1",
                "Umkleide Mannschaft",
                kindIdOf.apply("equipment_room"),
                "Einsatzumkleide",
                null);
        InventoryContainer spind = containerService.create(
                stationId, umkleide.id(), "UM-1-SP", "Spind 1", kindIdOf.apply("drawer"), "Einsatzbekleidung", null);
        InventoryContainer jackenkiste = containerService.create(
                stationId,
                spind.id(),
                "UM-1-SP-K1",
                "Jackenkiste",
                kindIdOf.apply("gear_box"),
                "Einsatzjacken & Wetterschutz",
                null);

        placeItemsInto(helm.id(), helmkisteEinsatz.id(), 6);
        placeItemsInto(helm.id(), helmkisteReserve.id(), 3);
        placeItemsInto(stiefel.id(), stiefelkiste.id(), 8);
        placeItemsInto(sporttasche.id(), umkleide.id(), 4);
        placeItemsInto(blouson.id(), jackenkiste.id(), 5);
        placeItemsInto(parka.id(), jackenkiste.id(), 4);
        placeItemsInto(latzhose.id(), spind.id(), 6);
    }

    private void placeItemsInto(int inventoryId, int containerId, int count) {
        var items = inventoryRepository.findItems(inventoryId);
        int placed = 0;
        for (var item : items) {
            if (placed >= count) break;
            if (item.containerId() != null) continue;
            custodyService.placeInContainer(item.id(), containerId);
            placed++;
        }
    }

    /**
     * The mixed drawer, with kinds in it.
     *
     * <p>The one inventory here that holds different things, so the one that can have kinds at all.
     * It is written the way a real drawer looks: two kinds with several pieces each, whose pieces
     * need no names of their own, and four one-offs with no kind, which is the ordinary state of
     * most pieces and the state every screen has to read without complaining. A field hangs on one
     * of the kinds rather than on the inventory, because a call sign is nonsense on a coffee machine
     * standing in the same cupboard.
     *
     * <p>Its owner is not on this instance, which makes the asserted half of the ownership model
     * visible, and it is the one inventory not marked as holding one thing in many copies, so the demo
     * shows the features that need that being withheld on it.
     */
    private void seedGemeindematerial(int stationId, int inventoryId) {
        var blau = artRepository.create(
                inventoryId, "Funkgerät blau", "Kanal 1 bis 4", 10, new Glyph("walkie-talkie", "#2563eb"));
        var gruen = artRepository.create(
                inventoryId, "Funkgerät grün", "Kanal 5 bis 8", 20, new Glyph("walkie-talkie", "#15803d"));
        var funk = tagRepository.create(stationId, "Funk", "#3694FF");
        var gemeinde = tagRepository.create(stationId, "Gemeinde", null);
        var radios = new ArrayList<InventoryItem>();
        for (int i = 1; i <= 3; i++) {
            radios.add(inventoryRepository.createItem(
                    inventoryId,
                    "GM-B%02d".formatted(i),
                    "Funkgerät blau",
                    null,
                    blau.id(),
                    null,
                    ItemOwner.CLUSTER,
                    null));
        }
        for (int i = 1; i <= 2; i++) {
            radios.add(inventoryRepository.createItem(
                    inventoryId,
                    "GM-G%02d".formatted(i),
                    "Funkgerät grün",
                    null,
                    gruen.id(),
                    null,
                    ItemOwner.CLUSTER,
                    null));
        }
        fieldDefinitionService.create(
                inventoryId,
                blau.id(),
                null,
                "call_sign",
                "Rufname",
                FieldType.TEXT,
                false,
                10,
                fieldDefinitionService.defaultConfig(FieldType.TEXT));

        var ladestation = inventoryRepository.createItem(
                inventoryId, "GM-0001", "Ladestation", null, null, ItemOwner.CLUSTER, null);
        inventoryRepository.createItem(inventoryId, "GM-0002", "Laminiergerät", null, null, ItemOwner.CLUSTER, null);
        var beamer = inventoryRepository.createItem(
                inventoryId, "GM-0003", "Beamer der Gemeinde", null, null, ItemOwner.CLUSTER, null);
        inventoryRepository.createItem(inventoryId, "GM-0004", "Kaffeemaschine", null, null, ItemOwner.CLUSTER, null);

        for (var radio : radios) {
            tagRepository.setItemTags(radio.id(), stationId, List.of(funk.id(), gemeinde.id()));
        }
        tagRepository.setItemTags(ladestation.id(), stationId, List.of(funk.id(), gemeinde.id()));
        tagRepository.setItemTags(beamer.id(), stationId, List.of(gemeinde.id()));
    }

    private void seedCustomFields(int stiefelId, int helmId) {
        FieldConfig.EnumConfig condition = new FieldConfig.EnumConfig(List.of(
                new FieldConfig.EnumConfig.EnumOption("new", "Neu"),
                new FieldConfig.EnumConfig.EnumOption("good", "Gut"),
                new FieldConfig.EnumConfig.EnumOption("worn", "Abgenutzt")));
        fieldDefinitionService.create(stiefelId, "last_service", "Letzter Service", FieldType.DATE, false, 10, null);
        fieldDefinitionService.create(stiefelId, "condition", "Zustand", FieldType.CHOICE, false, 20, condition);
        fieldDefinitionService.create(stiefelId, "notes", "Notizen", FieldType.TEXT, false, 30, null);
        fieldDefinitionService.create(
                stiefelId,
                "weight_kg",
                "Gewicht",
                FieldType.NUMBER,
                false,
                40,
                new FieldConfig.NumberConfig(BigDecimal.ZERO, BigDecimal.valueOf(50), BigDecimal.valueOf(0.1), "kg"));
        fieldDefinitionService.create(
                stiefelId,
                "owner_supplied",
                "Eigener Stiefel",
                FieldType.BOOLEAN,
                false,
                50,
                new FieldConfig.BooleanConfig("Ja", "Nein"));

        fieldDefinitionService.create(
                helmId,
                "size_cm",
                "Kopfumfang",
                FieldType.NUMBER,
                false,
                10,
                new FieldConfig.NumberConfig(BigDecimal.valueOf(50), BigDecimal.valueOf(65), BigDecimal.ONE, "cm"));

        var stiefelItems = inventoryRepository.findItems(stiefelId);
        int idx = 0;
        var conditions = List.of("new", "good", "worn");
        for (var item : stiefelItems) {
            LinkedHashMap<String, ItemFieldValues.FieldValue> values = new LinkedHashMap<>();
            values.put("condition", new ItemFieldValues.ItemEnumValue(conditions.get(idx % conditions.size())));
            values.put(
                    "last_service",
                    new ItemFieldValues.ItemDateValue(LocalDate.now().minusDays(30L * (idx % 12))));
            values.put(
                    "weight_kg",
                    new ItemFieldValues.ItemNumberValue(
                            BigDecimal.valueOf(1.2 + 0.1 * (idx % 5)).setScale(1, RoundingMode.HALF_UP)));
            if (idx % 3 == 0) {
                values.put("notes", new ItemFieldValues.ItemTextValue("Aus letzter Inventur"));
            }
            inventoryRepository.updateItem(
                    item.id(),
                    item.internalId(),
                    item.name(),
                    item.sizeId(),
                    item.artId(),
                    new InventoryItemMetadata(new ItemFieldValues(values)));
            idx++;
        }
        log.info("Demo: Seeded custom fields and storage containers for inventories {} and {}", stiefelId, helmId);
    }

    public void seedInventoryChecks(
            int stationId,
            Random rng,
            List<StationMember> betreuer,
            List<StationMember> anfaenger,
            List<StationMember> fortgeschritten) {
        var allKids = new ArrayList<>(anfaenger);
        allKids.addAll(fortgeschritten);

        int checkedCount = 0;
        for (StationMember allKid : allKids) {
            if (rng.nextInt(3) != 0) continue;
            var checker = betreuer.get(rng.nextInt(betreuer.size()));
            var check = inventoryCheckRepository.createCheck(stationId, allKid.id(), checker.id());

            var items = inventoryRepository.findItemsByMember(allKid.id());
            for (var item : items) {
                CheckResult result;
                int roll = rng.nextInt(20);
                if (roll == 0) {
                    result = CheckResult.LOST;
                } else if (roll < 3) {
                    result = CheckResult.NOT_IN_POSSESSION;
                } else {
                    result = CheckResult.CONFIRMED;
                }
                String note = result == CheckResult.LOST ? "Seit letzter Übung vermisst" : "";
                inventoryCheckRepository.createCheckItem(check.id(), item.id(), item.inventoryId(), result, note);
                if (result == CheckResult.LOST) {
                    custodyService.markLost(item.id(), note, null);
                }
            }
            checkedCount++;
        }
        log.info("Demo: Created inventory checks for {} members", checkedCount);
    }
}
