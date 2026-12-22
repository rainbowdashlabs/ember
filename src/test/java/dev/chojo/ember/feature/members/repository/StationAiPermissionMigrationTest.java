/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.members.entity.Permission;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The one-off grant that keeps the station's AI settings with whoever could set them through editing catalogs, run
 * over grants of members, groups and member types written before the permission existed. It runs twice to show that a
 * second run changes nothing.
 */
class StationAiPermissionMigrationTest extends RepositoryTestBase {
    private static final String PATCH = "database/postgresql/1/patch_102.sql";
    private static final String FROM =
            "-- The station's AI key, provider, model and prompt get a permission of their own.";

    private static Station station;
    private static int catalogEditor;
    private static int testConfigurer;
    private static int testManager;
    private static int catalogViewer;
    private static int editorGroup;

    @BeforeAll
    static void grantAndMigrate() throws IOException, SQLException {
        station = stationRepo.create("Station AI " + UUID.randomUUID());
        catalogEditor = memberWith(StationPermission.TEST_CATALOG_EDIT);
        testConfigurer = memberWith(StationPermission.TEST_CONFIGURE);
        testManager = memberWith(StationPermission.TEST_MANAGER);
        catalogViewer = memberWith(StationPermission.TEST_CATALOG_VIEW);
        editorGroup = memberGroupRepo.create(station.id(), "Kataloge").id();
        memberGroupRepo.addGroupPermission(editorGroup, idOf(StationPermission.TEST_CATALOG_EDIT));
        stationMemberRepo.setUserTypePermissions(
                station.id(), StationUserType.TEAM, List.of(idOf(StationPermission.TEST_MANAGER)));

        runMigration();
        runMigration();
    }

    @AfterAll
    static void cleanupStation() {
        stationRepo.delete(station.id());
    }

    /** Each permission that brought catalog editing keeps the station's AI settings, given once. */
    @Test
    void whoeverEditedCatalogsKeepsTheStationsAi() {
        assertEquals(
                Set.of(StationPermission.TEST_CATALOG_EDIT, StationPermission.STATION_AI),
                names(stationMemberRepo.findPermissions(catalogEditor)));
        assertEquals(
                Set.of(StationPermission.TEST_CONFIGURE, StationPermission.STATION_AI),
                names(stationMemberRepo.findPermissions(testConfigurer)));
        assertEquals(
                Set.of(StationPermission.TEST_MANAGER, StationPermission.STATION_AI),
                names(stationMemberRepo.findPermissions(testManager)));
        assertEquals(2, stationMemberRepo.findPermissions(catalogEditor).size());
    }

    /** A quiz permission that never set the station's AI is given nothing. */
    @Test
    void readingCatalogsGetsNothing() {
        assertEquals(
                Set.of(StationPermission.TEST_CATALOG_VIEW), names(stationMemberRepo.findPermissions(catalogViewer)));
    }

    /** A group and a member type that edited catalogs keep the station's AI settings as well. */
    @Test
    void groupsAndMemberTypesKeepTheStationsAi() {
        assertEquals(
                Set.of(StationPermission.TEST_CATALOG_EDIT, StationPermission.STATION_AI),
                names(memberGroupRepo.findGroupPermissions(editorGroup)));
        assertEquals(
                Set.of(StationPermission.TEST_MANAGER, StationPermission.STATION_AI),
                names(stationMemberRepo.findUserTypePermissions(station.id(), StationUserType.TEAM)));
    }

    private static int memberWith(StationPermission permission) {
        int memberId = stationMemberRepo
                .createWithoutAccount(station.id(), permission.name())
                .id();
        stationMemberRepo.grantPermission(memberId, idOf(permission));
        return memberId;
    }

    private static int idOf(StationPermission permission) {
        return stationMemberRepo.findPermissionByName(permission).orElseThrow().id();
    }

    private static Set<StationPermission> names(List<Permission> permissions) {
        return permissions.stream().map(Permission::permission).collect(Collectors.toSet());
    }

    private static void runMigration() throws IOException, SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.execute(patch().replace("ember_schema", schemaName));
        }
    }

    /** The grant alone, from its comment to the end of the release patch, where it stands last. */
    private static String patch() throws IOException {
        try (var in = Objects.requireNonNull(
                StationAiPermissionMigrationTest.class.getClassLoader().getResourceAsStream(PATCH))) {
            var patch = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return patch.substring(patch.indexOf(FROM));
        }
    }
}
