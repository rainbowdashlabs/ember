/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.CheckItemRequest;
import dev.chojo.ember.feature.inventory.entity.CheckResult;
import dev.chojo.ember.feature.inventory.entity.InventoryCheckScope;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class InventoryCheckServiceTest extends RepositoryTestBase {
    private static InventoryCheckService service;
    private static Station station;
    private static Account checkerAccount;
    private static Account targetAccount;
    private static StationMember checker;
    private static StationMember target;
    private static int inventoryId;
    private static int itemId;

    @BeforeAll
    static void setup() {
        var containerService =
                new InventoryContainerService(containerRepo, containerKindRepo, inventoryRepo, itemCustodyService);
        service = new InventoryCheckService(
                inventoryCheckRepo,
                inventoryRepo,
                stationMemberRepo,
                memberGroupRepo,
                accountRepo,
                memberIdentityFactory,
                containerService,
                itemCustodyService,
                inventoryService,
                selfCheckRepo,
                itemMovementService,
                new ItemDefectService(
                        inventoryRepo,
                        itemMovementService,
                        mock(StationService.class),
                        stationMemberRepo,
                        accountRepo,
                        procurementRepo,
                        new DomainEventBus(Set.of())));
        station = stationRepo.create("CheckSvcStation");
        checkerAccount = accountRepo.create("checker-svc@test.com", "Check", "Er");
        targetAccount = accountRepo.create("target-svc@test.com", "Target", "Member");
        checker = stationMemberRepo.create(station.id(), checkerAccount.id());
        target = stationMemberRepo.create(station.id(), targetAccount.id());

        stationMemberRepo.findPermissionByName(StationPermission.USER).ifPresent(r -> {
            stationMemberRepo.grantPermission(checker.id(), r.id());
            stationMemberRepo.grantPermission(target.id(), r.id());
        });

        var inv = inventoryRepo.create(station.id(), "CheckSvcInv", InventoryType.EXTERNAL, false);
        inventoryId = inv.id();
        var item = inventoryRepo.createItem(inv.id(), "CS-001", "Check Item", null, null);
        itemId = item.id();
        itemCustodyService.assignToMember(item.id(), target.id(), "");
    }

    @AfterAll
    static void cleanup() {
        inventoryRepo.delete(inventoryId);
        stationRepo.delete(station.id());
        accountRepo.delete(checkerAccount.id());
        accountRepo.delete(targetAccount.id());
    }

    @Test
    @Order(1)
    void getCheckOverview() {
        var overview = service.getCheckOverview(station.id());
        assertFalse(overview.isEmpty());
        assertTrue(overview.stream().anyMatch(s -> s.memberId() == target.id()));
    }

    @Test
    @Order(2)
    void overviewIncludesRoles() {
        var summary = service.getCheckOverview(station.id()).stream()
                .filter(s -> s.memberId() == target.id())
                .findFirst()
                .orElseThrow();
        assertNotNull(summary.userType());
    }

    @Test
    @Order(10)
    void startCheckLocksAndReturnsState() {
        var state = service.startCheck(station.id(), target.id(), checker.id());
        assertNotNull(state);
        assertFalse(state.assigned().isEmpty());

        var overview = service.getCheckOverview(station.id());
        var locked = overview.stream()
                .filter(s -> s.memberId() == target.id())
                .findFirst()
                .orElseThrow();
        assertTrue(locked.locked());
        assertEquals(checker.id(), locked.lockedBy());
    }

    @Test
    @Order(11)
    void startCheckOnLockedMemberReturnsStateForSameChecker() {
        var state = service.startCheck(station.id(), target.id(), checker.id());
        assertNotNull(state);
    }

    @Test
    @Order(20)
    void cancelCheckReleasesLock() {
        service.cancelCheck(target.id(), checker.id());
        var overview = service.getCheckOverview(station.id());
        var unlocked = overview.stream()
                .filter(s -> s.memberId() == target.id())
                .findFirst()
                .orElseThrow();
        assertFalse(unlocked.locked());
    }

    @Test
    @Order(30)
    void nextMemberFindsUnchecked() {
        var next = service.nextMember(station.id(), checker.id(), false);
        assertTrue(next.isPresent());
    }

    /**
     * A member who needs two of a thing and holds neither leaves two empty places, and a check has
     * to be able to show that about both. The key that holds a check's rows apart counted two rows with
     * no piece as one row, so closing such a check failed outright.
     */
    @Test
    @Order(39)
    void twoEmptyPlacesOfOneInventoryBothFitInACheck() {
        service.startCheck(station.id(), target.id(), checker.id());

        var results = List.of(
                new CheckItemRequest(null, inventoryId, CheckResult.NOT_IN_POSSESSION, ""),
                new CheckItemRequest(null, inventoryId, CheckResult.NOT_IN_POSSESSION, ""));
        var check = service.completeCheck(station.id(), target.id(), checker.id(), results);

        assertNotNull(check);
    }

    /** A check that finds a piece damaged marks it damaged with the note, and a confirmed piece stays whole. */
    @Test
    @Order(39)
    void aDamagedResultMarksThePieceDamaged() {
        int worn = inventoryRepo
                .createItem(inventoryId, "CHK-D1", "Beschädigtes Stück", null, null)
                .id();
        service.startCheck(station.id(), target.id(), checker.id());

        service.completeCheck(
                station.id(),
                target.id(),
                checker.id(),
                List.of(
                        new CheckItemRequest(worn, inventoryId, CheckResult.DAMAGED, "Riss im Ärmel"),
                        new CheckItemRequest(itemId, inventoryId, CheckResult.CONFIRMED, "")));

        var damaged = inventoryRepo.findItemById(worn).orElseThrow();
        assertNotNull(damaged.defectAt());
        assertEquals("Riss im Ärmel", damaged.defectNote());
        assertEquals(checker.id(), damaged.defectBy());
        assertNull(inventoryRepo.findItemById(itemId).orElseThrow().defectAt());
        inventoryRepo.deleteItem(worn);
    }

    /**
     * A check may not mark a piece of another station damaged or lost, and refuses before it writes anything;
     * a lost piece found damaged stays lost, and an overlong note is cut rather than stopping the check.
     */
    @Test
    @Order(39)
    void aCheckMarksOnlyItsOwnPiecesAndNeverStopsOnANote() {
        var elsewhere = stationRepo.create("CheckSvcElsewhere");
        try {
            int foreignInventory = inventoryRepo
                    .create(elsewhere.id(), "Fremd", InventoryType.INTERNAL, false)
                    .id();
            int foreign = inventoryRepo
                    .createItem(foreignInventory, "CHK-F1", "Fremdes Stück", null, null)
                    .id();
            service.startCheck(station.id(), target.id(), checker.id());
            var refused = assertThrows(
                    RefusalResponse.class,
                    () -> service.completeCheck(
                            station.id(),
                            target.id(),
                            checker.id(),
                            List.of(new CheckItemRequest(foreign, foreignInventory, CheckResult.DAMAGED, ""))));
            assertNotNull(refused);
            assertNull(inventoryRepo.findItemById(foreign).orElseThrow().defectAt());

            int lost = inventoryRepo
                    .createItem(inventoryId, "CHK-L1", "Verlorenes Stück", null, null)
                    .id();
            itemCustodyService.markLost(lost, null, null);
            int worn = inventoryRepo
                    .createItem(inventoryId, "CHK-D2", "Abgenutztes Stück", null, null)
                    .id();
            service.completeCheck(
                    station.id(),
                    target.id(),
                    checker.id(),
                    List.of(
                            new CheckItemRequest(lost, inventoryId, CheckResult.DAMAGED, ""),
                            new CheckItemRequest(worn, inventoryId, CheckResult.DAMAGED, "x".repeat(3000))));
            assertNull(inventoryRepo.findItemById(lost).orElseThrow().defectAt(), "a lost piece stays lost");
            assertEquals(
                    2000,
                    inventoryRepo.findItemById(worn).orElseThrow().defectNote().length());
            inventoryRepo.deleteItem(lost);
            inventoryRepo.deleteItem(worn);
        } finally {
            stationRepo.delete(elsewhere.id());
        }
    }

    @Test
    @Order(40)
    void completeCheck() {
        service.startCheck(station.id(), target.id(), checker.id());

        var results = List.of(new CheckItemRequest(itemId, inventoryId, CheckResult.CONFIRMED, "OK"));
        var check = service.completeCheck(station.id(), target.id(), checker.id(), results);
        assertNotNull(check);
        assertEquals(target.id(), check.memberId());

        var overview = service.getCheckOverview(station.id());
        var unlocked = overview.stream()
                .filter(s -> s.memberId() == target.id())
                .findFirst()
                .orElseThrow();
        assertFalse(unlocked.locked());
    }

    @Test
    @Order(41)
    void lastCheckDetail() {
        var detail = service.lastCheckDetail(target.id());
        assertTrue(detail.isPresent());
        assertNotNull(detail.get().check());
        assertFalse(detail.get().items().isEmpty());
    }

    @Test
    @Order(42)
    void lastCheckDetailForUncheckedMember() {
        assertTrue(service.lastCheckDetail(checker.id()).isEmpty());
    }

    @Test
    @Order(50)
    void completeCheckWithLostItem() {
        service.startCheck(station.id(), target.id(), checker.id());

        var results = List.of(new CheckItemRequest(itemId, inventoryId, CheckResult.LOST, "Lost it"));
        service.completeCheck(station.id(), target.id(), checker.id(), results);

        var item = inventoryRepo.findItemById(itemId);
        assertTrue(item.isPresent());
        assertNotNull(item.get().lostAt());
        itemCustodyService.markFound(itemId);
    }

    @Test
    @Order(55)
    void completeCheckWithMissingItemId() {
        service.startCheck(station.id(), target.id(), checker.id());

        var results = List.of(new CheckItemRequest(null, inventoryId, CheckResult.NOT_IN_POSSESSION, ""));
        var check = service.completeCheck(station.id(), target.id(), checker.id(), results);
        assertNotNull(check);
    }

    @Test
    @Order(60)
    void getRequiredItems() {
        var req = inventoryRepo.createRequirement(inventoryId, StationUserType.MEMBER, 0, null, 2);

        var required = service.getRequiredItems(station.id(), target.id());
        assertTrue(required.stream().anyMatch(r -> r.inventoryId() == inventoryId && r.requiredQuantity() == 2));

        inventoryRepo.deleteRequirement(req.id());
    }

    /**
     * A piece handed in for an exchange still counts as equipment the member has.
     *
     * <p>The check asks whether they are equipped, not what is in their hands this minute. Counting
     * only the assignment would report a gap for the whole run of an exchange, which over the body
     * above the station is weeks, and whoever walks the check would order a jacket that is in the post.
     */
    @Test
    @Order(60)
    void gearAwayInAnExchangeStillCounts() {
        var requirement = inventoryRepo.createRequirement(inventoryId, StationUserType.MEMBER, 0, null, 1);
        var movement = itemMovementService.create(
                station.id(),
                MovementPurpose.EXCHANGE,
                target.id(),
                "Target Member",
                itemId,
                inventoryId,
                null,
                null,
                "Zu klein",
                new ItemMovementService.Actor(target.id(), true),
                null);
        itemMovementService.acknowledge(
                movement.id(), movement.currentStepId(), new ItemMovementService.Actor(target.id(), true), "", null);

        var required = service.getRequiredItems(station.id(), target.id()).stream()
                .filter(row -> row.inventoryId() == inventoryId)
                .findFirst()
                .orElseThrow();

        assertEquals(1, required.assignedQuantity(), "handed in is not the same as missing");
        assertEquals(1, required.inExchangeQuantity(), "and the row says why it is not in their hands");

        itemMovementRepo.delete(movement.id());
        itemCustodyService.assignToMember(itemId, target.id(), "");
        inventoryRepo.deleteRequirement(requirement.id());
    }

    /**
     * A piece that is already on its way is named as such on the walk.
     *
     * <p>A second movement on one piece is refused, so the walk reads this to leave the swap out
     * instead of offering a button the station would only turn down.
     */
    @Test
    @Order(60)
    void aPieceAlreadyOnItsWayIsNamed() {
        var movement = itemMovementService.create(
                station.id(),
                MovementPurpose.EXCHANGE,
                target.id(),
                "Target Member",
                itemId,
                inventoryId,
                null,
                null,
                "Reißverschluss fehlt",
                new ItemMovementService.Actor(target.id(), true),
                null);

        var walking = service.startCheck(station.id(), target.id(), checker.id());
        assertTrue(walking.onTheMove().containsKey(itemId), "the walk is told what is running on the piece");

        itemMovementRepo.delete(movement.id());
        itemCustodyService.assignToMember(itemId, target.id(), "");

        var afterwards = service.startCheck(station.id(), target.id(), checker.id());
        assertFalse(afterwards.onTheMove().containsKey(itemId), "and claims nothing once it is over");
        service.cancelCheck(target.id(), checker.id());
    }

    @Test
    @Order(61)
    void getRequiredItemsEmpty() {
        var required = service.getRequiredItems(station.id(), target.id());
        assertTrue(required.isEmpty());
    }

    @Test
    @Order(70)
    void startCheckConflict() {
        service.startCheck(station.id(), target.id(), checker.id());

        var otherAccount = accountRepo.create("other-checker-svc@test.com", "Other", "Checker");
        var otherMember = stationMemberRepo.create(station.id(), otherAccount.id());

        var locked = assertThrows(
                RefusalResponse.class, () -> service.startCheck(station.id(), target.id(), otherMember.id()));
        assertEquals(InventoryRefusal.INVENTORY_CHECK_MEMBER_ALREADY_LOCKED, locked.refusal());

        service.cancelCheck(target.id(), checker.id());
        stationMemberRepo.delete(otherMember.id());
        accountRepo.delete(otherAccount.id());
    }

    @Test
    @Order(71)
    void cancelCheckWrongLockerDoesNothing() {
        service.startCheck(station.id(), target.id(), checker.id());
        service.cancelCheck(target.id(), target.id());
        var overview = service.getCheckOverview(station.id());
        var locked = overview.stream()
                .filter(s -> s.memberId() == target.id())
                .findFirst()
                .orElseThrow();
        assertTrue(locked.locked());
        service.cancelCheck(target.id(), checker.id());
    }

    @Test
    @Order(72)
    void nextMemberTeamOnly() {
        var next = service.nextMember(station.id(), checker.id(), true);
        assertNotNull(next);
    }

    @Test
    @Order(73)
    void lastCheckDetailWithNullItemId() {
        service.startCheck(station.id(), target.id(), checker.id());
        var results = List.of(new CheckItemRequest(null, inventoryId, CheckResult.NOT_IN_POSSESSION, "missing"));
        service.completeCheck(station.id(), target.id(), checker.id(), results);

        var detail = service.lastCheckDetail(target.id());
        assertTrue(detail.isPresent());
        assertTrue(detail.get().items().stream().anyMatch(i -> i.itemId() == null));
    }

    @Test
    @Order(74)
    void cancelCheckWhenNoLockDoesNothing() {
        service.cancelCheck(target.id(), checker.id());
        assertDoesNotThrow(() -> service.cancelCheck(target.id(), checker.id()));
    }

    @Test
    @Order(75)
    void getRequiredItemsWithGroupRequirement() {
        var group = memberGroupRepo.create(station.id(), "CheckGroup");
        memberGroupRepo.addMember(group.id(), target.id());

        var req = inventoryRepo.createRequirement(inventoryId, null, group.id(), null, 1);
        var required = service.getRequiredItems(station.id(), target.id());
        assertTrue(required.stream().anyMatch(r -> r.inventoryId() == inventoryId));

        inventoryRepo.deleteRequirement(req.id());
        memberGroupRepo.removeMember(group.id(), target.id());
        memberGroupRepo.delete(group.id());
    }

    @Test
    @Order(80)
    void containerCheckExpectedAndComplete() {
        var container = containerRepo.create(station.id(), null, null, "SvcCheckRoom", null, "", null);
        var bench = containerRepo.create(station.id(), container.id(), null, "Bench", null, "", null);
        var loose = inventoryRepo.createItem(inventoryId, "CCS-1", "Loose", null, null);
        var deepItem = inventoryRepo.createItem(inventoryId, "CCS-2", "Deep", null, null);
        inventoryRepo.setItemContainer(loose.id(), container.id());
        inventoryRepo.setItemContainer(deepItem.id(), bench.id());

        var shallow = service.expectedContainerItems(container.id(), false);
        assertEquals(1, shallow.size());
        assertEquals(loose.id(), shallow.getFirst().id());

        var deep = service.expectedContainerItems(container.id(), true);
        assertEquals(2, deep.size());

        var results = List.of(
                new CheckItemRequest(loose.id(), inventoryId, CheckResult.CONFIRMED, ""),
                new CheckItemRequest(deepItem.id(), inventoryId, CheckResult.LOST, "fehlt"));
        var completed = service.completeContainerCheck(station.id(), container.id(), checker.id(), true, results);
        assertEquals(InventoryCheckScope.CONTAINER, completed.scope());
        assertTrue(completed.deep());

        assertNotNull(inventoryRepo.findItemById(deepItem.id()).orElseThrow().lostAt());

        inventoryRepo.deleteItem(loose.id());
        inventoryRepo.deleteItem(deepItem.id());
        containerRepo.delete(bench.id());
        containerRepo.delete(container.id());
    }
}
