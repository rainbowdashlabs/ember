/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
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
    @Order(5)
    void keepsTheDifficultyAndRefusesOneOffTheScale() {
        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, CatalogMetadata.none(), 7));
        assertEquals(7, service.findCatalog(catalogId).orElseThrow().aiDifficulty());

        assertThrows(
                RefusalResponse.class,
                () -> service.updateCatalog(catalogId, "Updated Safety", "Updated", false, CatalogMetadata.none(), 11));
        assertEquals(7, service.findCatalog(catalogId).orElseThrow().aiDifficulty());

        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, CatalogMetadata.none(), 1));
        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, CatalogMetadata.none(), 10));
        assertThrows(
                RefusalResponse.class,
                () -> service.updateCatalog(catalogId, "Updated Safety", "Updated", false, CatalogMetadata.none(), 0));
        assertThrows(
                RefusalResponse.class,
                () -> service.createCatalog(station.id(), "Too hard", "", false, CatalogMetadata.none(), 11));
        assertTrue(service.updateCatalog(catalogId, "Updated Safety", "Updated", false, CatalogMetadata.none(), null));
        assertNull(service.findCatalog(catalogId).orElseThrow().aiDifficulty());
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
                station.id(), "English", "About pumps", false, new CatalogMetadata("en-GB", null, null, null), 6);
        var french = service.createCatalog(
                station.id(), "Francais", "", false, new CatalogMetadata("fr", null, null, null), null);

        var context = service.aiContextOf(english);
        assertEquals(new AiCatalogContext("English", "About pumps", 6, "en"), context);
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
