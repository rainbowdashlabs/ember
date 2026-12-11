/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.MemberMarkedFormer;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.members.entity.FormerBlock;
import dev.chojo.ember.feature.members.entity.FormerBlockKind;
import dev.chojo.ember.feature.members.entity.LeavingPoint;
import dev.chojo.ember.feature.members.entity.LeavingPointKind;
import dev.chojo.ember.feature.members.entity.SoleHolding;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FormerMemberServiceTest extends RepositoryTestBase {
    private static FormerMemberService service;
    private static Station station;
    private static Account account;
    private static StationMember member;

    @BeforeAll
    static void setup() {
        service = new FormerMemberService(
                stationMemberRepo,
                accountRepo,
                inventoryRepo,
                itemMovementService,
                memberGroupRepo,
                userTagRepo,
                attendanceRepo,
                profileFieldCore,
                mock(DocumentService.class),
                selfCheckService,
                new DomainEventBus(Set.of()),
                Set.of());
        station = stationRepo.create("FormerStation");
        account = accountRepo.create("former@test.com", "Former", "Member");
        member = stationMemberRepo.create(station.id(), account.id());

        stationMemberRepo
                .findPermissionByName(StationPermission.USER)
                .ifPresent(r -> stationMemberRepo.grantPermission(member.id(), r.id()));
        stationMemberRepo
                .findPermissionByName(StationPermission.LOGIN)
                .ifPresent(r -> stationMemberRepo.grantPermission(member.id(), r.id()));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void canMarkFormerReturnsNullForValidMember() {
        assertNull(service.canMarkFormer(member.id()));
    }

    @Test
    @Order(2)
    void canMarkFormerRejectsNonExistent() {
        assertNotNull(service.canMarkFormer(999999));
    }

    @Test
    @Order(10)
    void markFormerSetsFlag() {
        service.markFormer(member.id());
        var updated = stationMemberRepo.findById(member.id()).orElseThrow();
        assertTrue(updated.former());
    }

    @Test
    @Order(11)
    void markedFormerHasNoRoles() {
        var roles = stationMemberRepo.findPermissions(member.id());
        assertTrue(roles.isEmpty());
    }

    @Test
    @Order(12)
    void canMarkFormerRejectsAlreadyFormer() {
        assertNotNull(service.canMarkFormer(member.id()));
    }

    @Test
    @Order(13)
    void formerMemberPreservesDisplayName() {
        var updated = stationMemberRepo.findById(member.id()).orElseThrow();
        assertEquals("Former Member", updated.displayName());
    }

    /**
     * A member taken back on is a member again, but not somebody who signs in.
     *
     * <p>Signing in is something a guardian hands a child, so handing it back on a return nobody
     * asked about would give them an account their family never set up. Being a member is given back,
     * because that is what being taken back on means.
     */
    @Test
    @Order(20)
    void reactivateRestoresBeingAMemberButNotSigningIn() {
        service.reactivate(member.id());
        var updated = stationMemberRepo.findById(member.id()).orElseThrow();
        assertFalse(updated.former());
        var roles = stationMemberRepo.findPermissions(member.id());
        assertTrue(roles.stream().anyMatch(r -> r.permission() == StationPermission.USER));
        assertTrue(roles.stream().noneMatch(r -> r.permission() == StationPermission.LOGIN));
    }

    /** Somebody whose kind of membership signs in of its own accord gets that back with it. */
    @Test
    @Order(23)
    void reactivateGivesTheTeamTheirSignInBack() {
        var teamAccount = accountRepo.create("former-team@test.com", "Former", "Team");
        var teamMember = stationMemberRepo.create(station.id(), teamAccount.id());
        stationMemberRepo.setUserType(teamMember.id(), StationUserType.TEAM);
        service.markFormer(teamMember.id());

        service.reactivate(teamMember.id());

        var roles = stationMemberRepo.findPermissions(teamMember.id());
        assertTrue(roles.stream().anyMatch(r -> r.permission() == StationPermission.LOGIN));

        stationMemberRepo.delete(teamMember.id());
        accountRepo.delete(teamAccount.id());
    }

    @Test
    @Order(21)
    void reactivateRejectsNonFormer() {
        assertThrows(IllegalStateException.class, () -> service.reactivate(member.id()));
    }

    @Test
    @Order(22)
    void reactivateNonExistentMember() {
        assertThrows(IllegalStateException.class, () -> service.reactivate(999999));
    }

    @Test
    @Order(30)
    void canMarkFormerRejectsWithInventoryAssigned() {
        var acc = accountRepo.create("former-inv@test.com", "Inv", "Member");
        var mem = stationMemberRepo.create(station.id(), acc.id());
        stationMemberRepo
                .findPermissionByName(StationPermission.USER)
                .ifPresent(r -> stationMemberRepo.grantPermission(mem.id(), r.id()));

        var inv = inventoryRepo.create(station.id(), "FormerTestInv", InventoryType.INTERNAL, false);
        var item = inventoryRepo.createItem(inv.id(), "FT-001", "Former Test Item", null, null);
        itemCustodyService.assignToMember(item.id(), mem.id(), "");

        String result = service.canMarkFormer(mem.id());
        assertNotNull(result);
        assertTrue(result.contains("inventory"));

        inventoryRepo.delete(inv.id());
        stationMemberRepo.delete(mem.id());
        accountRepo.delete(acc.id());
    }

    @Test
    @Order(31)
    void canMarkFormerRejectsWithForbiddenRole() {
        var acc = accountRepo.create("former-mgr@test.com", "Mgr", "Member");
        var mem = stationMemberRepo.create(station.id(), acc.id());
        stationMemberRepo
                .findPermissionByName(StationPermission.STATION_ADMINISTRATOR)
                .ifPresent(r -> stationMemberRepo.grantPermission(mem.id(), r.id()));

        String result = service.canMarkFormer(mem.id());
        assertNotNull(result);

        stationMemberRepo.delete(mem.id());
        accountRepo.delete(acc.id());
    }

    @Test
    @Order(32)
    void markFormerThrowsWhenCannotMarkFormer() {
        assertThrows(IllegalStateException.class, () -> service.markFormer(999999));
    }

    /**
     * The check before marking a member former lists what keeps it from happening and what the other features still
     * hold open, which never keeps it from happening.
     */
    @Test
    @Order(40)
    void theCheckShowsBlocksAndOpenPoints() {
        var acc = accountRepo.create("former-check@test.com", "Check", "Member");
        var mem = stationMemberRepo.create(station.id(), acc.id());
        var inv = inventoryRepo.create(station.id(), "FormerCheckInv", InventoryType.INTERNAL, false);
        var item = inventoryRepo.createItem(inv.id(), "FC-001", "Former Check Item", null, null);
        var point = new LeavingPoint(LeavingPointKind.RUNNING_REIMBURSEMENTS, 1, 4590L, null);
        var checked = serviceWith(new DomainEventBus(Set.of()), new FakeCheck(point));

        var open = checked.check(stationSession(mem), mem.id());
        assertTrue(open.canMarkFormer());
        assertEquals(List.of(point), open.points());

        itemCustodyService.assignToMember(item.id(), mem.id(), "");
        var blocked = checked.check(stationSession(mem), mem.id());
        assertFalse(blocked.canMarkFormer());
        assertEquals(List.of(new FormerBlock(FormerBlockKind.INVENTORY, 1)), blocked.blocks());
        assertEquals(List.of(point), blocked.points());

        inventoryRepo.delete(inv.id());
        stationMemberRepo.delete(mem.id());
        accountRepo.delete(acc.id());
    }

    /**
     * Marking a member former reads the roles they hold alone while their permissions still show them, and the real
     * address of their account before the link goes, and hands both on once they left; a placeholder address is no
     * address.
     */
    @Test
    @Order(41)
    void markingFormerHandsOnTheRolesHeldAloneAndTheAddress() {
        var left = new ArrayList<MemberMarkedFormer>();
        var bus = new DomainEventBus(Set.of(new DomainEventHandler<MemberMarkedFormer>() {
            @Override
            public Class<MemberMarkedFormer> eventType() {
                return MemberMarkedFormer.class;
            }

            @Override
            public void handle(MemberMarkedFormer event) {
                left.add(event);
            }
        }));
        var check = new FakeCheck(null);
        var leaving = serviceWith(bus, check);
        var acc = accountRepo.create("former-leaves@test.com", "Leaves", "Member");
        var mem = stationMemberRepo.create(station.id(), acc.id());
        stationMemberRepo
                .findPermissionByName(StationPermission.USER)
                .ifPresent(r -> stationMemberRepo.grantPermission(mem.id(), r.id()));

        leaving.markFormer(mem.id());

        assertTrue(check.sawPermissions, "the roles held alone are read before the permissions go");
        assertEquals(
                List.of(new MemberMarkedFormer(
                        station.id(),
                        mem.id(),
                        List.of(new SoleHolding(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 7)),
                        "former-leaves@test.com")),
                left);

        var placeholder = accountRepo.create("former-nomail" + Account.SYNTHETIC_EMAIL_SUFFIX, "No", "Mail");
        var unmailed = stationMemberRepo.create(station.id(), placeholder.id());
        leaving.markFormer(unmailed.id());
        assertNull(left.getLast().mailAddress());

        stationMemberRepo.delete(mem.id());
        stationMemberRepo.delete(unmailed.id());
        accountRepo.delete(acc.id());
        accountRepo.delete(placeholder.id());
    }

    private static FormerMemberService serviceWith(DomainEventBus bus, FormerMemberCheck check) {
        return new FormerMemberService(
                stationMemberRepo,
                accountRepo,
                inventoryRepo,
                itemMovementService,
                memberGroupRepo,
                userTagRepo,
                attendanceRepo,
                profileFieldCore,
                mock(DocumentService.class),
                selfCheckService,
                bus,
                Set.of(check));
    }

    /** A feature that reports one open point and holds one account alone, noting whether it was asked in time. */
    private static final class FakeCheck implements FormerMemberCheck {
        private final @Nullable LeavingPoint point;
        private boolean sawPermissions;

        private FakeCheck(@Nullable LeavingPoint point) {
            this.point = point;
        }

        @Override
        public List<LeavingPoint> openPoints(StationSession viewer, int memberId) {
            return point == null ? List.of() : List.of(point);
        }

        @Override
        public List<SoleHolding> soleHoldings(int stationId, int memberId) {
            sawPermissions = !stationMemberRepo.findPermissions(memberId).isEmpty();
            return List.of(new SoleHolding(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 7));
        }
    }
}
