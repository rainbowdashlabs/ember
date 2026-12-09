/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QuizCatalogServiceTest extends RepositoryTestBase {
    private static QuizCatalogService service;
    private static Station station;
    private static int catalogId;
    private static int categoryId;

    @BeforeAll
    static void setup() {
        service = new QuizCatalogService(quizCatalogRepo);
        station = stationRepo.create("QuizCatalogSvcStation");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    @Test
    @Order(1)
    void createCatalog() {
        var catalog = service.createCatalog(
                station.id(), "Safety Quiz", "Safety questions", true, CatalogMetadata.none(), null);
        assertNotNull(catalog);
        assertEquals("Safety Quiz", catalog.name());
        catalogId = catalog.id();
    }

    @Test
    @Order(2)
    void findCatalogs() {
        assertTrue(service.findCatalogs(station.id()).stream().anyMatch(c -> c.id() == catalogId));
    }

    @Test
    @Order(3)
    void findCatalog() {
        assertTrue(service.findCatalog(catalogId).isPresent());
        assertTrue(service.findCatalog(99999).isEmpty());
    }

    @Test
    @Order(4)
    void updateCatalog() {
        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, CatalogMetadata.none(), null));
        assertFalse(service.updateCatalog(99999, "Nothing", "", false, CatalogMetadata.none(), null));
    }

    @Test
    @Order(4)
    void opensAndClosesTheCatalogToThePublicWebsite() {
        service.setPublicRender(catalogId, true);
        assertTrue(service.findCatalog(catalogId).orElseThrow().publicRender());
        service.setPublicRender(catalogId, false);
        assertFalse(service.findCatalog(catalogId).orElseThrow().publicRender());
        assertDoesNotThrow(() -> service.setPublicRender(99999, true));
    }

    @Test
    @Order(5)
    void keepsTheDifficultyRangeAndRefusesOneOffTheScaleOrReversed() {
        var none = CatalogMetadata.none();
        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, none, range(3, 6)));
        assertEquals(range(3, 6), service.findCatalog(catalogId).orElseThrow().aiDifficulty());

        assertThrows(
                RefusalResponse.class,
                () -> service.updateCatalog(catalogId, "Updated Safety", "Updated", false, none, range(3, 11)));
        assertThrows(
                RefusalResponse.class,
                () -> service.updateCatalog(catalogId, "Updated Safety", "Updated", false, none, range(6, 3)));
        assertThrows(
                RefusalResponse.class,
                () -> service.updateCatalog(catalogId, "Updated Safety", "Updated", false, none, range(0, 2)));
        assertEquals(range(3, 6), service.findCatalog(catalogId).orElseThrow().aiDifficulty());

        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, none, range(null, 7)));
        assertEquals(range(7, 7), service.findCatalog(catalogId).orElseThrow().aiDifficulty());
        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, none, range(3, null)));
        assertEquals(range(3, 3), service.findCatalog(catalogId).orElseThrow().aiDifficulty());
        assertThrows(
                RefusalResponse.class,
                () -> service.createCatalog(station.id(), "Too hard", "", false, none, range(9, 11)));
        assertThrows(
                RefusalResponse.class,
                () -> service.createCatalog(station.id(), "Reversed", "", false, none, range(6, 3)));
        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, none, null));
        assertEquals(
                DifficultyRange.ANY,
                service.findCatalog(catalogId).orElseThrow().aiDifficulty());
    }

    private static DifficultyRange range(Integer min, Integer max) {
        return new DifficultyRange(min, max);
    }

    @Test
    @Order(6)
    void findTrainingCatalogs() {
        assertFalse(service.findTrainingCatalogs(station.id()).stream().anyMatch(c -> c.id() == catalogId));

        service.updateCatalog(catalogId, "Updated Safety", "Updated", true, CatalogMetadata.none(), null);
        assertTrue(service.findTrainingCatalogs(station.id()).stream().anyMatch(c -> c.id() == catalogId));
    }

    @Test
    @Order(7)
    void theAiWritesInTheCatalogsLanguageWhenItHasPromptsForIt() {
        var english = service.createCatalog(
                station.id(),
                "English",
                "About pumps",
                false,
                new CatalogMetadata("en-GB", null, null, null),
                DifficultyRange.level(6));
        var french = service.createCatalog(
                station.id(), "Francais", "", false, new CatalogMetadata("fr", null, null, null), null);

        var context = service.aiContextOf(english);
        assertEquals(new AiCatalogContext("English", "About pumps", DifficultyRange.level(6), "en"), context);
        assertEquals(
                service.aiContextOf(
                                service.createCatalog(station.id(), "Plain", "", false, CatalogMetadata.none(), null))
                        .locale(),
                service.aiContextOf(french).locale());
    }

    @Test
    @Order(10)
    void createCategory() {
        var category = service.createCategory(station.id(), "Fire Safety", "Fire questions", 0);
        assertNotNull(category);
        categoryId = category.id();
    }

    @Test
    @Order(11)
    void findCategories() {
        assertTrue(service.findCategories(station.id()).stream().anyMatch(c -> c.id() == categoryId));
    }

    @Test
    @Order(12)
    void findCategory() {
        assertTrue(service.findCategory(categoryId).isPresent());
        assertTrue(service.findCategory(99999).isEmpty());
    }

    @Test
    @Order(13)
    void updateCategory() {
        assertTrue(service.updateCategory(categoryId, "Updated Fire", "Updated", 1));
        assertFalse(service.updateCategory(99999, "Nothing", "", 0));
    }

    @Test
    @Order(90)
    void deleteCategory() {
        assertTrue(service.deleteCategory(categoryId));
        assertFalse(service.deleteCategory(categoryId));
    }

    @Test
    @Order(91)
    void deleteCatalog() {
        assertTrue(service.deleteCatalog(catalogId));
        assertFalse(service.deleteCatalog(catalogId));
    }
}
