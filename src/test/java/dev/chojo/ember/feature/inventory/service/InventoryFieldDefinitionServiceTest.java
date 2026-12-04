/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.FieldConfig;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryFieldDefinition;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryFieldDefinitionRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.FieldTypes;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryFieldDefinitionServiceTest {

    private final InventoryFieldDefinitionRepository repository =
            Mockito.mock(InventoryFieldDefinitionRepository.class);
    private final InventoryArtRepository artRepository = Mockito.mock(InventoryArtRepository.class);
    private final InventoryRepository inventoryRepository = Mockito.mock(InventoryRepository.class);
    private final InventoryFieldDefinitionService service =
            new InventoryFieldDefinitionService(repository, artRepository, inventoryRepository);

    private static InventoryFieldDefinition definition(int inventoryId, String key, FieldType type, FieldConfig cfg) {
        return new InventoryFieldDefinition(7, inventoryId, null, null, key, "Label", type, false, 0, cfg, false);
    }

    private static InventoryArt art(int id, int inventoryId) {
        return new InventoryArt(id, inventoryId, "Funk", "", 0, "funk", null, null, null, "");
    }

    private static InventoryItem item(int id, int inventoryId) {
        return new InventoryItem(
                id,
                inventoryId,
                "INT-1",
                "Piece",
                null,
                null,
                InventoryItemMetadata.empty(),
                null,
                null,
                null,
                null,
                ItemOwner.STATION,
                null,
                null,
                null,
                ItemCustody.WITH_OWNER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    @Test
    void createValidatesAndDelegates() {
        Mockito.when(repository.findInventoryLevel(1)).thenReturn(List.of());
        Mockito.when(repository.create(
                        Mockito.eq(1),
                        Mockito.isNull(),
                        Mockito.isNull(),
                        Mockito.eq("weight"),
                        Mockito.eq("Weight"),
                        Mockito.eq(FieldType.NUMBER),
                        Mockito.eq(false),
                        Mockito.eq(0),
                        Mockito.any(FieldConfig.class),
                        Mockito.eq(false)))
                .thenAnswer(inv -> definition(1, "weight", FieldType.NUMBER, service.defaultConfig(FieldType.NUMBER)));
        InventoryFieldDefinition created = service.create(1, "weight", "Weight", FieldType.NUMBER, false, 0, null);
        assertEquals("weight", created.key());

        ArgumentCaptor<FieldConfig> configCaptor = ArgumentCaptor.forClass(FieldConfig.class);
        Mockito.verify(repository)
                .create(
                        Mockito.eq(1),
                        Mockito.isNull(),
                        Mockito.isNull(),
                        Mockito.eq("weight"),
                        Mockito.eq("Weight"),
                        Mockito.eq(FieldType.NUMBER),
                        Mockito.eq(false),
                        Mockito.eq(0),
                        configCaptor.capture(),
                        Mockito.eq(false));
        assertEquals(service.defaultConfig(FieldType.NUMBER), configCaptor.getValue());
    }

    @Test
    void createRefusesBothLevelsAtOnce() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, 2, 3, "key", "Lbl", FieldType.TEXT, false, 0, null));
    }

    @Test
    void createRefusesAKindOfAnotherInventory() {
        Mockito.when(artRepository.findById(42)).thenReturn(Optional.of(art(42, 9)));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, 42, null, "key", "Lbl", FieldType.TEXT, false, 0, null));
        Mockito.verify(repository, Mockito.never())
                .create(
                        Mockito.anyInt(),
                        Mockito.any(),
                        Mockito.any(),
                        Mockito.anyString(),
                        Mockito.anyString(),
                        Mockito.any(),
                        Mockito.anyBoolean(),
                        Mockito.anyInt(),
                        Mockito.any(),
                        Mockito.anyBoolean());
    }

    @Test
    void createRefusesAPieceOfAnotherInventory() {
        Mockito.when(inventoryRepository.findItemById(42)).thenReturn(Optional.of(item(42, 9)));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, null, 42, "key", "Lbl", FieldType.TEXT, false, 0, null));
    }

    @Test
    void createRefusesAKindOrPieceThatIsGone() {
        Mockito.when(artRepository.findById(42)).thenReturn(Optional.empty());
        Mockito.when(inventoryRepository.findItemById(43)).thenReturn(Optional.empty());
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, 42, null, "key", "Lbl", FieldType.TEXT, false, 0, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, null, 43, "key", "Lbl", FieldType.TEXT, false, 0, null));
    }

    @Test
    void createAcceptsAKindOfTheSameInventory() {
        Mockito.when(artRepository.findById(42)).thenReturn(Optional.of(art(42, 1)));
        Mockito.when(repository.findByArt(42)).thenReturn(List.of());
        Mockito.when(repository.create(
                        Mockito.eq(1),
                        Mockito.eq(42),
                        Mockito.isNull(),
                        Mockito.eq("band"),
                        Mockito.eq("Band"),
                        Mockito.eq(FieldType.TEXT),
                        Mockito.eq(false),
                        Mockito.eq(0),
                        Mockito.any(FieldConfig.class),
                        Mockito.eq(false)))
                .thenAnswer(inv -> definition(1, "band", FieldType.TEXT, service.defaultConfig(FieldType.TEXT)));
        assertEquals(
                "band",
                service.create(1, 42, null, "band", "Band", FieldType.TEXT, false, 0, null)
                        .key());
    }

    @Test
    void createRejectsInvalidKey() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, "Bad Key", "X", FieldType.TEXT, false, 0, null));
        assertThrows(
                IllegalArgumentException.class, () -> service.create(1, null, "X", FieldType.TEXT, false, 0, null));
    }

    @Test
    void createRejectsBlankLabel() {
        assertThrows(
                IllegalArgumentException.class, () -> service.create(1, "key", "  ", FieldType.TEXT, false, 0, null));
    }

    @Test
    void createRejectsMissingType() {
        assertThrows(IllegalArgumentException.class, () -> service.create(1, "key", "Lbl", null, false, 0, null));
    }

    @Test
    void createRejectsConfigTypeMismatch() {
        FieldConfig.TextConfig text = new FieldConfig.TextConfig(false, 10);
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, "key", "Lbl", FieldType.NUMBER, false, 0, text));
    }

    @Test
    void createRejectsDuplicateKey() {
        Mockito.when(repository.findInventoryLevel(1))
                .thenReturn(
                        List.of(definition(1, "weight", FieldType.NUMBER, service.defaultConfig(FieldType.NUMBER))));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(1, "weight", "Weight", FieldType.NUMBER, false, 0, null));
    }

    @Test
    void updatePathsAndGuards() {
        InventoryFieldDefinition existing =
                definition(1, "weight", FieldType.NUMBER, service.defaultConfig(FieldType.NUMBER));
        Mockito.when(repository.findById(7)).thenReturn(Optional.of(existing));
        Mockito.when(repository.update(
                        Mockito.eq(7),
                        Mockito.anyString(),
                        Mockito.anyBoolean(),
                        Mockito.anyInt(),
                        Mockito.any(FieldConfig.class),
                        Mockito.anyBoolean()))
                .thenReturn(true);

        Optional<InventoryFieldDefinition> updated = service.update(7, "Weight Label", true, 5, null, false);
        assertTrue(updated.isPresent());
        assertSame(existing, updated.get());

        assertThrows(IllegalArgumentException.class, () -> service.update(7, "  ", true, 0, null, false));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.update(7, "Label", true, 0, new FieldConfig.TextConfig(false, 10), false));

        Mockito.when(repository.findById(99)).thenReturn(Optional.empty());
        assertTrue(service.update(99, "Label", true, 0, null, false).isEmpty());

        Mockito.when(repository.update(
                        Mockito.eq(7),
                        Mockito.anyString(),
                        Mockito.anyBoolean(),
                        Mockito.anyInt(),
                        Mockito.any(FieldConfig.class),
                        Mockito.anyBoolean()))
                .thenReturn(false);
        assertTrue(service.update(7, "Other", false, 0, null, false).isEmpty());
    }

    @Test
    void deleteAndPresenceProbeDelegate() {
        Mockito.when(repository.delete(7)).thenReturn(true);
        assertTrue(service.delete(7));
        Mockito.when(repository.fieldHasAnyValue(1, "weight")).thenReturn(true);
        assertTrue(service.fieldHasAnyValue(1, "weight"));
    }

    @Test
    void findByInventoryAndFindByIdDelegate() {
        InventoryFieldDefinition definition =
                definition(1, "weight", FieldType.NUMBER, service.defaultConfig(FieldType.NUMBER));
        Mockito.when(repository.findByInventory(1)).thenReturn(List.of(definition));
        Mockito.when(repository.findById(7)).thenReturn(Optional.of(definition));
        assertEquals(1, service.findByInventory(1).size());
        assertTrue(service.findById(7).isPresent());
    }

    @Test
    void createRefusesATypeAnInventoryDoesNotOffer() {
        var refused = assertThrows(
                RefusalResponse.class, () -> service.create(1, "link", "Link", FieldType.URL, false, 0, null));
        assertEquals(InventoryRefusal.INVENTORY_FIELD_TYPE_NOT_OFFERED, refused.refusal());
        Mockito.verify(repository, Mockito.never())
                .create(
                        Mockito.anyInt(),
                        Mockito.any(),
                        Mockito.any(),
                        Mockito.anyString(),
                        Mockito.anyString(),
                        Mockito.any(),
                        Mockito.anyBoolean(),
                        Mockito.anyInt(),
                        Mockito.any(),
                        Mockito.anyBoolean());
    }

    @Test
    void aTypeAnInventoryDoesNotOfferHasNoDefaultConfig() {
        assertThrows(IllegalArgumentException.class, () -> service.defaultConfig(FieldType.URL));
    }

    @Test
    void defaultConfigsCoverEveryType() {
        for (FieldType type : FieldTypes.INVENTORY) {
            FieldConfig cfg = service.defaultConfig(type);
            assertEquals(type, cfg.fieldType());
            String json = cfg.toJson();
            assertFalse(json.isBlank());
            assertSame(type, FieldConfig.parse(type, json).fieldType());
        }
    }

    private static InventoryFieldDefinition at(
            @Nullable Integer artId, @Nullable Integer itemId, String key, String label, int sortOrder) {
        return new InventoryFieldDefinition(
                sortOrder + 100,
                1,
                artId,
                itemId,
                key,
                label,
                FieldType.TEXT,
                false,
                sortOrder,
                new FieldConfig.TextConfig(false, 200),
                false);
    }

    @Test
    void createHandsTheShareFlagOn() {
        Mockito.when(repository.findInventoryLevel(1)).thenReturn(List.of());
        Mockito.when(repository.create(
                        Mockito.eq(1),
                        Mockito.isNull(),
                        Mockito.isNull(),
                        Mockito.eq("length"),
                        Mockito.eq("Length"),
                        Mockito.eq(FieldType.TEXT),
                        Mockito.eq(false),
                        Mockito.eq(0),
                        Mockito.any(FieldConfig.class),
                        Mockito.eq(true)))
                .thenAnswer(inv -> at(null, null, "length", "Length", 0));
        assertEquals(
                "length",
                service.create(1, null, null, "length", "Length", FieldType.TEXT, false, 0, null, true)
                        .key());
    }

    @Test
    void createRefusesSharingAFieldNamingMembers() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.create(1, null, null, "holder", "Holder", FieldType.MEMBER, false, 0, null, true));
        assertEquals(InventoryRefusal.FIELD_NAMING_MEMBERS_NOT_SHARED, refused.refusal());
    }

    @Test
    void updateRefusesSharingAFieldNamingMembers() {
        InventoryFieldDefinition holder = new InventoryFieldDefinition(
                7, 1, null, null, "holder", "Holder", FieldType.MEMBER, false, 0, new FieldConfig.DateConfig(), false);
        Mockito.when(repository.findById(7)).thenReturn(Optional.of(holder));
        var refused = assertThrows(RefusalResponse.class, () -> service.update(7, "Holder", false, 0, null, true));
        assertEquals(InventoryRefusal.FIELD_NAMING_MEMBERS_NOT_SHARED, refused.refusal());
        Mockito.verify(repository, Mockito.never())
                .update(
                        Mockito.anyInt(),
                        Mockito.anyString(),
                        Mockito.anyBoolean(),
                        Mockito.anyInt(),
                        Mockito.any(),
                        Mockito.anyBoolean());
    }

    @Test
    void updateHandsTheShareFlagOn() {
        InventoryFieldDefinition existing = at(null, null, "length", "Length", 0);
        Mockito.when(repository.findById(existing.id())).thenReturn(Optional.of(existing));
        Mockito.when(repository.update(
                        Mockito.eq(existing.id()),
                        Mockito.eq("Length"),
                        Mockito.eq(false),
                        Mockito.eq(0),
                        Mockito.any(FieldConfig.class),
                        Mockito.eq(true)))
                .thenReturn(true);
        assertTrue(service.update(existing.id(), "Length", false, 0, null, true).isPresent());
    }

    @Test
    void aPieceLaidOutUnderAnotherKindTakesThatKindsFieldsAndKeepsItsOwn() {
        InventoryItem piece = item(5, 1);
        Mockito.when(artRepository.findById(42)).thenReturn(Optional.of(art(42, 1)));
        Mockito.when(repository.findInventoryLevel(1))
                .thenReturn(List.of(at(null, null, "note", "Note", 0), at(null, null, "length", "Length", 1)));
        Mockito.when(repository.findByArt(42))
                .thenReturn(List.of(at(42, null, "length", "Kind length", 1), at(42, null, "band", "Band", 2)));
        Mockito.when(repository.findByItem(5)).thenReturn(List.of(at(null, 5, "band", "Own band", 2)));

        List<InventoryFieldDefinition> fields = service.resolveForItemAsKind(piece, 42);

        assertEquals(
                List.of("note", "length", "band"),
                fields.stream().map(InventoryFieldDefinition::key).toList());
        assertEquals(
                List.of("Note", "Kind length", "Own band"),
                fields.stream().map(InventoryFieldDefinition::label).toList());
    }

    @Test
    void aPieceIsNotLaidOutUnderAKindOfAnotherInventory() {
        Mockito.when(artRepository.findById(42)).thenReturn(Optional.of(art(42, 9)));
        Mockito.when(artRepository.findById(43)).thenReturn(Optional.empty());
        var elsewhere = assertThrows(RefusalResponse.class, () -> service.resolveForItemAsKind(item(5, 1), 42));
        assertEquals(InventoryRefusal.FIELD_KIND_NOT_HERE_FOR_PIECE, elsewhere.refusal());
        var gone = assertThrows(RefusalResponse.class, () -> service.resolveForItemAsKind(item(5, 1), 43));
        assertEquals(InventoryRefusal.FIELD_KIND_NOT_HERE_FOR_PIECE, gone.refusal());
    }

    @Test
    void aNewPieceGetsTheInventorysFieldsAndThoseOfItsKind() {
        Mockito.when(artRepository.findById(42)).thenReturn(Optional.of(art(42, 1)));
        Mockito.when(repository.findInventoryLevel(1)).thenReturn(List.of(at(null, null, "length", "Length", 0)));
        Mockito.when(repository.findByArt(42))
                .thenReturn(List.of(at(42, null, "length", "Kind length", 0), at(42, null, "band", "Band", 1)));

        assertEquals(
                List.of("Length"),
                service.resolveForNewPiece(1, null).stream()
                        .map(InventoryFieldDefinition::label)
                        .toList());
        assertEquals(
                List.of("Kind length", "Band"),
                service.resolveForNewPiece(1, 42).stream()
                        .map(InventoryFieldDefinition::label)
                        .toList());
        Mockito.verify(repository, Mockito.never()).findByItem(Mockito.anyInt());
    }

    @Test
    void aNewPieceIsNotLaidOutUnderAKindOfAnotherInventory() {
        Mockito.when(artRepository.findById(42)).thenReturn(Optional.of(art(42, 9)));
        var refused = assertThrows(RefusalResponse.class, () -> service.resolveForNewPiece(1, 42));
        assertEquals(InventoryRefusal.FIELD_KIND_NOT_HERE_FOR_INVENTORY, refused.refusal());
    }

    @Test
    void updateWithoutTheSwitchKeepsItAsItWas() {
        InventoryFieldDefinition shared = new InventoryFieldDefinition(
                12,
                1,
                null,
                null,
                "length",
                "Length",
                FieldType.TEXT,
                false,
                0,
                new FieldConfig.TextConfig(false, 200),
                true);
        Mockito.when(repository.findById(12)).thenReturn(Optional.of(shared));
        Mockito.when(repository.update(
                        Mockito.eq(12),
                        Mockito.anyString(),
                        Mockito.anyBoolean(),
                        Mockito.anyInt(),
                        Mockito.any(FieldConfig.class),
                        Mockito.anyBoolean()))
                .thenReturn(true);

        service.update(12, "Length", false, 0, null, null);

        Mockito.verify(repository)
                .update(
                        Mockito.eq(12),
                        Mockito.eq("Length"),
                        Mockito.eq(false),
                        Mockito.eq(0),
                        Mockito.any(FieldConfig.class),
                        Mockito.eq(true));
    }

    @Test
    void aPieceLaidOutWithoutAKindKeepsTheInventorysFieldsAndItsOwn() {
        InventoryItem piece = item(5, 1);
        Mockito.when(repository.findInventoryLevel(1)).thenReturn(List.of(at(null, null, "note", "Note", 0)));
        Mockito.when(repository.findByItem(5)).thenReturn(List.of(at(null, 5, "plate", "Plate", 1)));

        assertEquals(
                List.of("note", "plate"),
                service.resolveForItemWithoutKind(piece).stream()
                        .map(InventoryFieldDefinition::key)
                        .toList());
        Mockito.verify(repository, Mockito.never()).findByArt(Mockito.anyInt());
    }
}
