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
import dev.chojo.ember.event.events.MemberMarkedFormer;
import dev.chojo.ember.event.events.StationAudienceChanged;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.attendance.repository.AttendanceRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.ItemMovementService;
import dev.chojo.ember.feature.inventory.service.SelfCheckService;
import dev.chojo.ember.feature.members.entity.FormerBlock;
import dev.chojo.ember.feature.members.entity.FormerBlockKind;
import dev.chojo.ember.feature.members.entity.FormerCheckReport;
import dev.chojo.ember.feature.members.entity.LeavingPoint;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.SoleHolding;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.repository.UserTagRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Service for managing former members including converting active members to former status,
 * tracking departure reasons, and cleaning up associated data (inventory, attendance, roles).
 *
 * <p>Other features take part through the {@link FormerMemberCheck}s bound for them: they show what stays open
 * before a member is marked former, and note the roles the member held alone while that can still be read.
 */
@Singleton
public class FormerMemberService {
    private static final Logger log = LoggerFactory.getLogger(FormerMemberService.class);

    private final StationMemberRepository memberRepository;
    private final AccountRepository accountRepository;
    private final InventoryRepository inventoryRepository;
    private final ItemMovementService movementService;
    private final MemberGroupRepository groupRepository;
    private final UserTagRepository tagRepository;
    private final AttendanceRepository attendanceRepository;
    private final ProfileFieldCore profileFields;
    private final DocumentService documentService;
    private final SelfCheckService selfCheckService;
    private final Set<FormerMemberCheck> checks;

    private final DomainEventBus eventBus;

    @Inject
    public FormerMemberService(
            StationMemberRepository memberRepository,
            AccountRepository accountRepository,
            InventoryRepository inventoryRepository,
            ItemMovementService movementService,
            MemberGroupRepository groupRepository,
            UserTagRepository tagRepository,
            AttendanceRepository attendanceRepository,
            ProfileFieldCore profileFields,
            DocumentService documentService,
            SelfCheckService selfCheckService,
            DomainEventBus eventBus,
            Set<FormerMemberCheck> checks) {
        this.eventBus = eventBus;
        this.checks = checks;
        this.selfCheckService = selfCheckService;
        this.memberRepository = memberRepository;
        this.accountRepository = accountRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementService = movementService;
        this.groupRepository = groupRepository;
        this.tagRepository = tagRepository;
        this.attendanceRepository = attendanceRepository;
        this.profileFields = profileFields;
        this.documentService = documentService;
    }

    /**
     * Check if a member can be marked as former.
     *
     * @return null if OK, error message otherwise
     */
    public @Nullable String canMarkFormer(int memberId) {
        if (memberRepository.findById(memberId).isEmpty()) return "Member not found";
        return blocksFor(memberId).stream()
                .findFirst()
                .map(FormerMemberService::explained)
                .orElse(null);
    }

    private static String explained(FormerBlock block) {
        return switch (block.kind()) {
            case ALREADY_FORMER -> "Member is already former";
            case INVENTORY -> "Member still has " + block.count() + " inventory items assigned";
            case ROLE -> "Member managers, managers, and admins cannot become former members";
        };
    }

    /**
     * What marking a member former would meet, as the reader may see it: what keeps it from happening, and what the
     * other features of the station still hold open for them.
     *
     * @param viewer   who asks
     * @param memberId the member, already checked to be of the viewer's station
     * @return the report
     */
    public FormerCheckReport check(StationSession viewer, int memberId) {
        var blocks = blocksFor(memberId);
        List<LeavingPoint> points = new ArrayList<>();
        checks.forEach(check -> points.addAll(check.openPoints(viewer, memberId)));
        return new FormerCheckReport(blocks.isEmpty(), blocks, List.copyOf(points));
    }

    /**
     * What keeps an existing member from being marked former: being former already, pieces of the inventory still
     * with them, or a role of looking after others or running the station.
     */
    private List<FormerBlock> blocksFor(int memberId) {
        var member = memberRepository.findById(memberId).orElse(null);
        if (member == null) return List.of();
        if (member.former()) return List.of(new FormerBlock(FormerBlockKind.ALREADY_FORMER, 0));

        List<FormerBlock> blocks = new ArrayList<>();
        var assignedItems = inventoryRepository.findItemsByMember(memberId);
        if (!assignedItems.isEmpty()) {
            blocks.add(new FormerBlock(FormerBlockKind.INVENTORY, assignedItems.size()));
        }

        var roles = memberRepository.findPermissions(memberId);
        boolean hasForbiddenRole = roles.stream()
                .anyMatch(r -> r.permission() == StationPermission.MEMBER_GUARDIAN
                        || r.permission() == StationPermission.STATION_ADMINISTRATOR);
        if (hasForbiddenRole) {
            blocks.add(new FormerBlock(FormerBlockKind.ROLE, 0));
        }
        return blocks;
    }

    /**
     * Mark a member as former. Performs all cleanup:
     * - Remove all roles (especially LOGIN)
     * - Remove manager relations (both directions)
     * - Close the movements of theirs still open, keeping the record of where their pieces went
     * - Close any self-check they were still holding
     * - Remove from all groups
     * - Remove from all tags
     * - Delete absences
     * - Set former flag
     *
     * <p>Their name is frozen onto the member row as they were known, the register name and what
     * the station called them together, because the account it was read from is detached here and
     * nothing afterwards can take the two apart again. A history naming somebody who left should
     * still read as the person the station remembers.
     *
     * <p>The roles they held alone and the real mail address of their account are read first, while their groups,
     * tags and account link still show them, and go out with {@link MemberMarkedFormer} once they left, after the
     * station's audience changed.
     */
    public void markFormer(int memberId) {
        String check = canMarkFormer(memberId);
        if (check != null) {
            throw new IllegalStateException(check);
        }

        log.info("Marking member {} as former", memberId);

        var leaving = memberRepository.findById(memberId).orElseThrow();
        List<SoleHolding> soleHoldings = soleHoldings(leaving.stationId(), memberId);
        String mailAddress = realMailAddress(leaving.accountId());

        memberRepository.revokeAllPermissions(memberId);

        List<Integer> linkedAccounts = linkedAccounts(memberId);
        memberRepository.removeAllManagers(memberId);
        memberRepository.removeAllManaged(memberId);

        movementService.closeForALeavingMember(memberId, "Mitglied ist ausgeschieden");

        selfCheckService.closeAllFor(memberId);

        var groups = groupRepository.findGroupsForMember(memberId);
        for (var group : groups) {
            groupRepository.removeMember(group.id(), memberId);
        }

        var tags = tagRepository.findTagsForMember(memberId);
        for (var tag : tags) {
            tagRepository.removeMember(tag.id(), memberId);
        }

        attendanceRepository.deleteAbsencesByMember(memberId);

        profileFields.clearOnArchive(memberId);

        documentService.memberLeaves(memberId, DocumentService.Leaving.ARCHIVED);

        var member = memberRepository.findById(memberId).orElseThrow();
        Integer accountId = member.accountId();
        if (accountId != null) {
            var account = accountRepository.findById(accountId).orElse(null);
            String frozen = account != null ? NameParts.of(account).identified() : "";
            memberRepository.setDisplayNameAndClearAccount(memberId, frozen == null ? "" : frozen);
        }

        memberRepository.setFormer(memberId, true);

        log.info("Member {} marked as former", memberId);
        eventBus.publish(StationAudienceChanged.at(member.stationId()));
        linkedAccounts.forEach(linked -> eventBus.publish(StationAudienceChanged.ofAccount(linked)));
        eventBus.publish(new MemberMarkedFormer(member.stationId(), memberId, soleHoldings, mailAddress));
    }

    private List<SoleHolding> soleHoldings(int stationId, int memberId) {
        List<SoleHolding> holdings = new ArrayList<>();
        checks.forEach(check -> holdings.addAll(check.soleHoldings(stationId, memberId)));
        return List.copyOf(holdings);
    }

    /** The address of the member's account where it is one mail can reach, not a placeholder; null otherwise. */
    private @Nullable String realMailAddress(@Nullable Integer accountId) {
        if (accountId == null) return null;
        return accountRepository
                .findById(accountId)
                .map(Account::email)
                .filter(Account::isRealEmail)
                .orElse(null);
    }

    /**
     * Takes a former member back on.
     *
     * <p>They are given back the right to be a member and, where their kind of membership signs in of
     * its own accord, the right to sign in. A member or somebody on a trial does not: signing in is
     * something their guardian hands them, and handing it back on a return nobody asked about would
     * give a child an account their family never set up.
     */
    public void reactivate(int memberId) {
        var member = memberRepository.findById(memberId).orElse(null);
        if (member == null) throw new IllegalStateException("Member not found");
        if (!member.former()) throw new IllegalStateException("Member is not former");

        log.info("Reactivating former member {}", memberId);

        memberRepository.setFormer(memberId, false);

        if (signsInOfItsOwnAccord(member.userType())) {
            memberRepository
                    .findPermissionByName(StationPermission.LOGIN)
                    .ifPresent(r -> memberRepository.grantPermission(memberId, r.id()));
        }
        memberRepository
                .findPermissionByName(StationPermission.USER)
                .ifPresent(r -> memberRepository.grantPermission(memberId, r.id()));

        log.info("Former member {} reactivated", memberId);
        eventBus.publish(StationAudienceChanged.at(member.stationId()));
    }

    /** Whether this kind of membership carries the right to sign in without anybody granting it. */
    private static boolean signsInOfItsOwnAccord(StationUserType userType) {
        return userType != null && List.of(userType.defaultPermissions()).contains(StationPermission.LOGIN);
    }

    /**
     * The accounts whose guardian links change when a member leaves: their own, those of their
     * guardians and those of the people they look after. Whether an account has a guardian decides
     * whether it may use messages at every station it belongs to.
     */
    private List<Integer> linkedAccounts(int memberId) {
        List<Integer> accounts = new ArrayList<>();
        memberRepository.findById(memberId).map(StationMember::accountId).ifPresent(accounts::add);
        memberRepository.findManagers(memberId).stream()
                .map(StationMember::accountId)
                .filter(Objects::nonNull)
                .forEach(accounts::add);
        memberRepository.findManaged(memberId).stream()
                .map(StationMember::accountId)
                .filter(Objects::nonNull)
                .forEach(accounts::add);
        return accounts;
    }
}
