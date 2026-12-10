/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Question catalogs and the station-wide categories they draw from, plus the subset of
 * catalogs members may train against.
 */
@Singleton
public class QuizCatalogService {
    private static final Set<String> PROMPT_LANGUAGES = Set.of("de", "en");
    private static final Logger log = LoggerFactory.getLogger(QuizCatalogService.class);

    private final QuizCatalogRepository catalogRepository;

    @Inject
    public QuizCatalogService(QuizCatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    public List<QuizCatalog> findCatalogs(int stationId) {
        return catalogRepository.findByStation(stationId);
    }

    public Optional<QuizCatalog> findCatalog(int id) {
        return catalogRepository.findById(id);
    }

    /**
     * What the AI is told about a catalog. Its prompts are written in the catalog's language when that is one
     * with prompts of its own, and in the station's language otherwise.
     */
    public AiCatalogContext aiContextOf(QuizCatalog catalog) {
        String language = catalog.metadata().language();
        String locale = language != null && PROMPT_LANGUAGES.contains(baseLanguage(language))
                ? baseLanguage(language)
                : catalogRepository.findLanguage(catalog.id());
        return new AiCatalogContext(catalog.name(), catalog.description(), catalog.aiDifficulty(), locale);
    }

    private static DifficultyRange closed(@Nullable DifficultyRange range) {
        return range == null ? DifficultyRange.ANY : range.closed();
    }

    private static String baseLanguage(String tag) {
        int separator = tag.indexOf('-');
        return (separator < 0 ? tag : tag.substring(0, separator)).toLowerCase(Locale.ROOT);
    }

    /**
     * @param aiDifficulty the range of difficulty the questions are meant to lie in, open for none
     */
    public QuizCatalog createCatalog(
            int stationId,
            String name,
            String description,
            boolean trainingEnabled,
            CatalogMetadata metadata,
            @Nullable DifficultyRange aiDifficulty) {
        var catalog =
                catalogRepository.create(stationId, name, description, trainingEnabled, metadata, closed(aiDifficulty));
        log.info("Created quiz catalog {} for station {}", catalog.id(), stationId);
        return catalog;
    }

    /**
     * @param aiDifficulty the range of difficulty the questions are meant to lie in, open for none
     */
    public boolean updateCatalog(
            int id,
            String name,
            String description,
            boolean trainingEnabled,
            CatalogMetadata metadata,
            @Nullable DifficultyRange aiDifficulty) {
        boolean updated =
                catalogRepository.update(id, name, description, trainingEnabled, metadata, closed(aiDifficulty));
        if (updated) {
            log.info("Updated quiz catalog {}", id);
        } else {
            log.warn("Update for quiz catalog {} affected zero rows", id);
        }
        return updated;
    }

    /**
     * Opens a catalog to the quiz block of the public website, or closes it again. Only a catalog opened this way
     * can be picked for the block, and only its questions are drawn there.
     *
     * @param id           the catalog
     * @param publicRender whether the public website may draw its questions
     */
    public void setPublicRender(int id, boolean publicRender) {
        if (catalogRepository.setPublicRender(id, publicRender)) {
            log.info("Quiz catalog {} is {} on the public website", id, publicRender ? "usable" : "no longer usable");
        }
    }

    public boolean deleteCatalog(int id) {
        boolean deleted = catalogRepository.delete(id);
        if (deleted) {
            log.info("Deleted quiz catalog {}", id);
        } else {
            log.warn("Delete for quiz catalog {} affected zero rows", id);
        }
        return deleted;
    }

    public List<QuizCatalog> findTrainingCatalogs(int stationId) {
        return catalogRepository.findTrainingCatalogs(stationId);
    }

    public List<QuizCategory> findCategories(int stationId) {
        return catalogRepository.findCategoriesByStation(stationId);
    }

    public Optional<QuizCategory> findCategory(int id) {
        return catalogRepository.findCategoryById(id);
    }

    public QuizCategory createCategory(int stationId, String name, String description, int position) {
        var category = catalogRepository.createCategory(stationId, name, description, position);
        log.info("Created quiz category {} for station {}", category.id(), stationId);
        return category;
    }

    public boolean updateCategory(int id, String name, String description, int position) {
        boolean updated = catalogRepository.updateCategory(id, name, description, position);
        if (updated) {
            log.info("Updated quiz category {}", id);
        } else {
            log.warn("Update for quiz category {} affected zero rows", id);
        }
        return updated;
    }

    public boolean deleteCategory(int id) {
        boolean deleted = catalogRepository.deleteCategory(id);
        if (deleted) {
            log.info("Deleted quiz category {}", id);
        } else {
            log.warn("Delete for quiz category {} affected zero rows", id);
        }
        return deleted;
    }
}
