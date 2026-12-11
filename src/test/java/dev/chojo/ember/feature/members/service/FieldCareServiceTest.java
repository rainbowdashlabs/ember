/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The caretakers of a field are set and read only within one station. */
class FieldCareServiceTest extends RepositoryTestBase {
    private static final Set<StationPermission> EDITOR =
            Set.of(StationPermission.MEMBER_FIELDS, StationPermission.MEMBER_READ, StationPermission.MEMBER_EDIT);
    private static FieldCareService service;
    private static Station station;
    private static Station other;

    @BeforeAll
    static void setup() {
        service = new FieldCareService(fieldCareRepo, profileFieldRepo, memberGroupRepo);
        station = stationRepo.create("Field Care Service");
        other = stationRepo.create("Field Care Service Elsewhere");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(other.id());
    }

    @Test
    void caretakersAreSetAndReadForTheFieldAndTheGroup() {
        var field = profileFieldRepo.create(
                station.id(), "Juleica", FieldType.DATE, ProfileFieldConfig.parse("{}"), false, false, null);
        var youth = memberGroupRepo.create(station.id(), "Jugendleitung");

        var saved = service.replace(
                station.id(),
                field.id(),
                List.of(
                        new FieldCare(field.id(), youth.id(), FieldCareAccess.READ),
                        new FieldCare(field.id(), youth.id(), FieldCareAccess.EDIT)),
                EDITOR);

        var expected = List.of(new FieldCare(field.id(), youth.id(), FieldCareAccess.EDIT));
        assertEquals(expected, saved, "a group named twice keeps the last access");
        assertEquals(expected, service.caretakersOf(station.id(), field.id()));
        assertEquals(expected, service.caredBy(station.id(), youth.id()));
    }

    @Test
    void nothingOfAnotherStationIsReached() {
        var field = profileFieldRepo.create(
                station.id(), "Atemschutz", FieldType.DATE, ProfileFieldConfig.parse("{}"), false, false, null);
        var foreignField = profileFieldRepo.create(
                other.id(), "Fremd", FieldType.DATE, ProfileFieldConfig.parse("{}"), false, false, null);
        var foreignGroup = memberGroupRepo.create(other.id(), "Fremde");

        assertEquals(
                MemberRefusal.PROFILE_FIELD_GROUP_NOT_HERE,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.replace(
                                        station.id(),
                                        field.id(),
                                        List.of(new FieldCare(field.id(), foreignGroup.id(), FieldCareAccess.READ)),
                                        EDITOR))
                        .refusal());
        assertEquals(
                GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                assertThrows(RefusalResponse.class, () -> service.caretakersOf(station.id(), foreignField.id()))
                        .refusal());
        assertEquals(
                GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.replace(station.id(), foreignField.id(), List.of(), EDITOR))
                        .refusal());
        assertEquals(
                GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                assertThrows(RefusalResponse.class, () -> service.caredBy(station.id(), foreignGroup.id()))
                        .refusal());
    }

    /**
     * Whoever configures the fields gives a group no more than they reach: reading needs the right to read the
     * register, writing the right to edit it. Keeping or lowering what a group has needs neither.
     */
    @Test
    void aGroupIsGivenNoMoreThanTheGranterReaches() {
        var field = profileFieldRepo.create(
                station.id(), "Gehalt", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        var board = memberGroupRepo.create(station.id(), "Kasse");
        var configurer = Set.of(StationPermission.MEMBER_FIELDS);
        var reader = Set.of(StationPermission.MEMBER_FIELDS, StationPermission.MEMBER_READ);
        var read = List.of(new FieldCare(field.id(), board.id(), FieldCareAccess.READ));
        var edit = List.of(new FieldCare(field.id(), board.id(), FieldCareAccess.EDIT));

        assertRefusedGrant(() -> service.replace(station.id(), field.id(), read, configurer));
        service.replace(station.id(), field.id(), read, reader);
        assertRefusedGrant(() -> service.replace(station.id(), field.id(), edit, reader));
        service.replace(station.id(), field.id(), edit, EDITOR);

        assertEquals(edit, service.replace(station.id(), field.id(), edit, configurer), "kept as it was");
        assertEquals(read, service.replace(station.id(), field.id(), read, configurer), "lowered");
        assertEquals(List.of(), service.replace(station.id(), field.id(), List.of(), configurer), "taken away");
    }

    private static void assertRefusedGrant(Executable call) {
        assertEquals(
                MemberRefusal.FIELD_CARE_GRANTS_MORE_THAN_YOURS,
                assertThrows(RefusalResponse.class, call).refusal());
    }
}
