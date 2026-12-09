/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * The file shape a question catalog is exported to and imported from.
 *
 * <p>Categories are addressed by a key the file itself defines rather than by a database id. A
 * file travels between stations, and an id from the station that wrote it names nothing at the
 * station that reads it.
 *
 * <p>The question type and the config arrive as raw text and JSON rather than as parsed values.
 * A file written by hand gets both wrong regularly, and reading them here rather than in Jackson
 * is what lets the import answer with every problem it found instead of the first one.
 *
 * @param formatVersion which shape the file was written in
 * @param catalog       the catalog it describes
 * @param categories    the categories its questions refer to
 * @param questions     the questions, created in the order they appear
 */
public record CatalogTransfer(
        int formatVersion,
        CatalogTransferInfo catalog,
        List<CatalogTransferCategory> categories,
        List<CatalogTransferQuestion> questions) {

    /** The shape written by this version. */
    public static final int FORMAT_VERSION = 2;

    public CatalogTransfer {
        categories = categories != null ? List.copyOf(categories) : List.of();
        questions = questions != null ? List.copyOf(questions) : List.of();
    }

    /**
     * @param name            the catalog name, the one part a file cannot leave out
     * @param description     what the catalog is for
     * @param trainingEnabled whether members may train against it
     * @param metadata        where the questions came from
     * @param aiDifficulty    the range of difficulty the questions are meant to lie in, open when none is given
     */
    public record CatalogTransferInfo(
            String name,
            String description,
            boolean trainingEnabled,
            CatalogMetadata metadata,
            DifficultyRange aiDifficulty) {

        public CatalogTransferInfo {
            description = description != null ? description : "";
            metadata = CatalogMetadata.orNone(metadata);
            if (aiDifficulty == null) aiDifficulty = DifficultyRange.ANY;
        }
    }

    /**
     * @param key         how the questions in this file refer to the category, absent in a file the
     *                    import refuses
     * @param name        the category name, matched against the station's own categories on import
     * @param description what the category covers, used only when the category has to be created
     * @param position    where it sorts, used only when the category has to be created
     */
    public record CatalogTransferCategory(@Nullable String key, String name, String description, int position) {

        public CatalogTransferCategory {
            description = description != null ? description : "";
        }
    }

    /**
     * @param categoryKey      the {@link CatalogTransferCategory#key()} this question belongs to, or absent
     * @param quizQuestionType the {@link QuizQuestionType} name, resolved on import
     * @param title            the question text
     * @param description      supplementary text
     * @param imageUrl         an illustrating image already reachable by URL
     * @param points           the manual point value, one when absent
     * @param autoPoints       whether points are derived from the config, on when absent
     * @param config           the config of the question's type
     * @param position         where it sorts inside the catalog, its index in the file when absent
     * @param image            the file of the question's main picture inside a catalog archive, absent in
     *                         a plain catalog file and for a question without a picture
     * @param pictures         the further pictures the question's config names, each with its file inside
     *                         a catalog archive; absent in a plain catalog file
     * @param source           the {@link QuizQuestionSource} name, a person's question when absent or unknown
     * @param difficulty       how hard the question is, 1 to 10, absent when it is not rated
     * @param explanation      why the answer is right, absent when the question has none
     */
    public record CatalogTransferQuestion(
            @Nullable String categoryKey,
            String quizQuestionType,
            String title,
            String description,
            @Nullable String imageUrl,
            @Nullable Double points,
            @Nullable Boolean autoPoints,
            JsonNode config,
            @Nullable Integer position,
            @Nullable String image,
            @Nullable List<CatalogTransferPicture> pictures,
            @Nullable String source,
            @Nullable Integer difficulty,
            @Nullable String explanation) {

        /** A question of a file written before questions carried an explanation. */
        public CatalogTransferQuestion(
                @Nullable String categoryKey,
                String quizQuestionType,
                String title,
                String description,
                @Nullable String imageUrl,
                @Nullable Double points,
                @Nullable Boolean autoPoints,
                JsonNode config,
                @Nullable Integer position,
                @Nullable String image,
                @Nullable List<CatalogTransferPicture> pictures,
                @Nullable String source,
                @Nullable Integer difficulty) {
            this(
                    categoryKey,
                    quizQuestionType,
                    title,
                    description,
                    imageUrl,
                    points,
                    autoPoints,
                    config,
                    position,
                    image,
                    pictures,
                    source,
                    difficulty,
                    null);
        }

        public List<CatalogTransferPicture> picturesOrNone() {
            return pictures != null ? pictures : List.of();
        }

        /**
         * Where the question comes from, a person's question when the file names no source or one this
         * version does not know.
         */
        public QuizQuestionSource sourceOrHuman() {
            return QuizQuestionSource.readOrHuman(source);
        }
    }

    /**
     * A further picture of a question inside a catalog archive.
     *
     * @param key  the key the question's config names the picture by in the file
     * @param file the picture's file inside the archive
     */
    public record CatalogTransferPicture(String key, String file) {}
}
