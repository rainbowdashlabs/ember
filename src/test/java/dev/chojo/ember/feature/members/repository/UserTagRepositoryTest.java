/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.RuleNode;
import dev.chojo.ember.feature.members.entity.RuleOperator;
import dev.chojo.ember.feature.members.entity.RuleOwner;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.entity.TagVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class UserTagRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int tagId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("UserTag Station");
        account = accountRepo.create("utag@test.com", "UT", "User");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void create() {
        var tag = userTagRepo.create(station.id(), "Anfaenger");
        assertNotNull(tag);
        assertEquals("Anfaenger", tag.name());
        tagId = tag.id();
    }

    @Test
    @Order(2)
    void findById() {
        assertTrue(userTagRepo.findById(tagId).isPresent());
        assertTrue(userTagRepo.findById(99999).isEmpty());
    }

    @Test
    @Order(3)
    void findByStation() {
        var tags = userTagRepo.findByStation(station.id());
        assertEquals(1, tags.size());
    }

    @Test
    @Order(4)
    void update() {
        assertTrue(userTagRepo.update(tagId, "Fortgeschritten", null, TagVisibility.PLAIN, 0));
        assertEquals(
                "Fortgeschritten", userTagRepo.findById(tagId).orElseThrow().name());
    }

    @Test
    @Order(5)
    void updateNonExistent() {
        assertFalse(userTagRepo.update(99999, "Nope", null, TagVisibility.PLAIN, 0));
    }

    @Test
    @Order(10)
    void addMember() {
        userTagRepo.addMember(tagId, member.id());
        var members = userTagRepo.findMembers(tagId);
        assertEquals(1, members.size());
        assertEquals(member.id(), members.getFirst().id());
    }

    @Test
    @Order(11)
    void addMemberIdempotent() {
        userTagRepo.addMember(tagId, member.id());
        assertEquals(1, userTagRepo.findTagsForMember(member.id()).size());
    }

    @Test
    @Order(12)
    void findTagsForMember() {
        var tags = userTagRepo.findTagsForMember(member.id());
        assertEquals(1, tags.size());
        assertEquals(tagId, tags.getFirst().id());
    }

    @Test
    @Order(13)
    void removeMember() {
        assertTrue(userTagRepo.removeMember(tagId, member.id()));
        assertTrue(userTagRepo.findTagsForMember(member.id()).isEmpty());
    }

    @Test
    @Order(14)
    void removeMemberNotFound() {
        assertFalse(userTagRepo.removeMember(tagId, member.id()));
    }

    @Test
    @Order(15)
    void setMembers() {
        userTagRepo.setMembers(tagId, List.of(member.id()));
        assertEquals(1, userTagRepo.findTagsForMember(member.id()).size());
        userTagRepo.setMembers(tagId, List.of());
        assertTrue(userTagRepo.findTagsForMember(member.id()).isEmpty());
    }

    /**
     * A tag holds members of its own station only. Naming somebody of another station used to put them on
     * the tag, after which listing the tag's members read their name and address across the boundary.
     */
    @Test
    @Order(16)
    void aMemberOfAnotherStationIsNeitherAddedNorListed() {
        var elsewhere = stationRepo.create("UserTag Other Station");
        var stranger = accountRepo.create("utag-other@test.com", "UT", "Other");
        var foreign = stationMemberRepo.create(elsewhere.id(), stranger.id());
        try {
            userTagRepo.setMembers(tagId, List.of(member.id(), foreign.id()));

            assertEquals(
                    List.of(member.id()),
                    userTagRepo.findMembers(tagId).stream()
                            .map(StationMember::id)
                            .toList());
            assertTrue(userTagRepo.findTagsForMember(foreign.id()).isEmpty());
        } finally {
            userTagRepo.setMembers(tagId, List.of());
            stationRepo.delete(elsewhere.id());
            accountRepo.delete(stranger.id());
        }
    }

    @Test
    @Order(99)
    void delete() {
        assertTrue(userTagRepo.delete(tagId));
        assertTrue(userTagRepo.findById(tagId).isEmpty());
    }

    @Test
    void aRuleAskingAboutATagCountsAsAUse() {
        var asked = userTagRepo.create(station.id(), "Asked By Rule");
        var group = memberGroupRepo.create(station.id(), "Asking Rule");
        assertEquals(0, userTagRepo.countSelectingUses(asked.id()));

        memberRuleRepo.replace(
                station.id(), RuleOwner.group(group.id()), RuleNode.all(RuleNode.tag(RuleOperator.IN, asked.id())));

        assertEquals(1, userTagRepo.countSelectingUses(asked.id()));
        memberRuleRepo.delete(RuleOwner.group(group.id()));
    }

    /**
     * A check counts wherever it sits in the rule of a group or a public tag, nested blocks included, and not in
     * the rule of a private tag.
     */
    @Test
    void aNestedCheckCountsForAPublicTagAndNotForAPrivateOne() {
        var asked = userTagRepo.create(station.id(), "Asked Nested");
        var publicOwner =
                RuleOwner.tag(userTagRepo.create(station.id(), "Public Asker").id());
        var privateOwner = RuleOwner.tag(userTagRepo
                .create(station.id(), "Private Asker", null, TagVisibility.PRIVATE)
                .id());
        var nested = RuleNode.all(RuleNode.any(RuleNode.tag(RuleOperator.IN, asked.id())));
        try {
            memberRuleRepo.replace(station.id(), privateOwner, nested);
            assertEquals(0, userTagRepo.countSelectingUses(asked.id()));

            memberRuleRepo.replace(station.id(), publicOwner, nested);
            assertEquals(1, userTagRepo.countSelectingUses(asked.id()));
        } finally {
            memberRuleRepo.delete(publicOwner);
            memberRuleRepo.delete(privateOwner);
        }
    }
}
