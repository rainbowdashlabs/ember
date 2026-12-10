/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federationgroup.transport.GroupsOnTheMove;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@Tag("database")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StationExportServiceTest extends RepositoryTestBase {
    private static StationExportService exportService;
    private static int stationId;

    @Test
    @Order(1)
    void setup() {
        exportService = new StationExportService(
                stationRepo,
                TestStationKeys.transfer(),
                TestStationKeys.partnersLeftBehind(),
                mock(GroupsOnTheMove.class),
                TestStationKeys.aiKeyTransfer(),
                new Api());

        var station = stationRepo.create("Export Test Station");
        stationId = station.id();

        Account account = accountRepo.create("export-test@example.com", "Max", "Mustermann", true);
        StationMember member = stationMemberRepo.create(stationId, account.id());

        var group = memberGroupRepo.create(stationId, "Anfänger");
        memberGroupRepo.addMember(group.id(), member.id());

        var telefon = profileFieldRepo.create(
                stationId, "Telefon", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(telefon.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
    }

    @Test
    @Order(2)
    @SuppressWarnings("unchecked")
    void exportTableContainsStationInfo() {
        var data = exportService.exportTable(stationId, "station", 0, 500);

        assertEquals("station", data.get("table"));
        assertNotNull(data.get("appVersion"));

        var station = (Map<String, Object>) data.get("station");
        assertEquals("Export Test Station", station.get("name"));
    }

    @Test
    @Order(3)
    @SuppressWarnings("unchecked")
    void exportTableContainsMembers() {
        var data = exportService.exportTable(stationId, "station_member", 0, 500);

        var members = (List<Map<String, Object>>) data.get("station_member");
        assertFalse(members.isEmpty());
        assertNull(
                members.getFirst().get("account_id"),
                "the account id is an ignored column; the importer matches by account email instead");
        assertEquals("export-test@example.com", members.getFirst().get("account_email"));
    }

    @Test
    @Order(4)
    @SuppressWarnings("unchecked")
    void exportTableContainsGroups() {
        var data = exportService.exportTable(stationId, "member_group", 0, 500);

        var groups = (List<Map<String, Object>>) data.get("member_group");
        assertFalse(groups.isEmpty());
        assertEquals("Anfänger", groups.getFirst().get("name"));
    }

    @Test
    @Order(5)
    @SuppressWarnings("unchecked")
    void exportTableContainsProfileFields() {
        var data = exportService.exportTable(stationId, "profile_field", 0, 500);

        var fields = (List<Map<String, Object>>) data.get("profile_field");
        assertFalse(fields.isEmpty());
        assertEquals("Telefon", fields.getFirst().get("name"));
    }

    @Test
    @Order(6)
    @SuppressWarnings("unchecked")
    void paginationWorks() {
        var page1 = exportService.exportTable(stationId, "station_member", 0, 1);
        var members1 = (List<Map<String, Object>>) page1.get("station_member");
        assertEquals(1, members1.size());

        var page2 = exportService.exportTable(stationId, "station_member", 1, 1);
        var members2 = (List<Map<String, Object>>) page2.get("station_member");
        assertTrue(members2.isEmpty());
    }

    @Test
    @Order(10)
    @SuppressWarnings("unchecked")
    void exportTableContainsAccountsThroughCustomScope() {
        var data = exportService.exportTable(stationId, "account", 0, 500);

        var accounts = (List<Map<String, Object>>) data.get("account");
        assertFalse(accounts.isEmpty());
        assertEquals("export-test@example.com", accounts.getFirst().get("email"));
        assertEquals("Max", accounts.getFirst().get("first_name"));
    }

    @Test
    @Order(11)
    @SuppressWarnings("unchecked")
    void exportTableContainsDisabledModulesAsFlatList() {
        stationRepo.setDisabledModules(stationId, Set.of(StationModule.LOST_AND_FOUND));
        var data = exportService.exportTable(stationId, "station_disabled_module", 0, 500);

        var modules = (List<Object>) data.get("station_disabled_module");
        assertFalse(modules.isEmpty());
        assertEquals("LOST_AND_FOUND", modules.getFirst());
    }

    @Test
    @Order(7)
    void transferTokenWorks() {
        String encoded = exportService.createTransferToken(stationId);
        assertNotNull(encoded);
        String rawToken = StationExportService.parseToken(encoded).orElseThrow().token();

        var result = exportService.validateToken(rawToken);
        assertTrue(result.isPresent());
        assertEquals(stationId, result.get());

        exportService.markTransferComplete(stationId);
        assertTrue(exportService.validateToken(rawToken).isEmpty());
    }

    @Test
    @Order(8)
    void validateTokenWithoutConsuming() {
        String encoded = exportService.createTransferToken(stationId);
        assertNotNull(encoded);
        String rawToken = StationExportService.parseToken(encoded).orElseThrow().token();

        var first = exportService.validateToken(rawToken);
        assertTrue(first.isPresent());
        var second = exportService.validateToken(rawToken);
        assertTrue(second.isPresent());

        exportService.abortTransfer(stationId);
        var afterAbort = exportService.validateToken(rawToken);
        assertTrue(afterAbort.isEmpty());
    }

    @Test
    @Order(9)
    void invalidTokenFails() {
        var result = exportService.validateToken("invalid-token-123");
        assertTrue(result.isEmpty());
    }
}
