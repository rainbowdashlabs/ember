/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * What the open web may see of a station's quiz: the catalogs it made public and one random
 * question from them, for the quiz teaser on a public page, together with the pictures of the
 * questions in those catalogs.
 *
 * <p>A picture is only handed out for a question in a public catalog of the station named in the
 * address. Every miss, whether the station, the question, the picture or the publicness is what is
 * missing, ends in the same refusal, so the open web learns nothing about what exists behind it.
 */
@Singleton
public class PublicQuizService {
    private final QuizCatalogRepository catalogs;
    private final StationRepository stations;
    private final ModuleAvailability modules;
    private final QuizQuestionImageService questionImages;
    private final QuizQuestionPictureService questionPictures;

    @Inject
    public PublicQuizService(
            QuizCatalogRepository catalogs,
            StationRepository stations,
            ModuleAvailability modules,
            QuizQuestionImageService questionImages,
            QuizQuestionPictureService questionPictures) {
        this.catalogs = catalogs;
        this.stations = stations;
        this.modules = modules;
        this.questionImages = questionImages;
        this.questionPictures = questionPictures;
    }

    /**
     * The station behind a public quiz address. One whose quiz is switched off, by itself or its
     * cluster, has no public quiz and answers as if it were not here.
     */
    private Station station(UUID stationUid) {
        var station = stations.findByUid(stationUid).orElseThrow(QuizRefusal.PUBLIC_QUIZ_STATION_NOT_HERE::raise);
        if (StationModule.QUIZ.isOffIn(modules.disabledAt(station.id()))) {
            throw QuizRefusal.PUBLIC_QUIZ_STATION_NOT_HERE.raise();
        }
        return station;
    }

    /**
     * The station behind a public picture address, refused like a missing picture when it is not
     * here, so a picture address does not distinguish a missing station from a missing picture.
     */
    public int resolvePictureStation(UUID stationUid) {
        return stations.findByUid(stationUid)
                .filter(station -> !StationModule.QUIZ.isOffIn(modules.disabledAt(station.id())))
                .orElseThrow(QuizRefusal.QUIZ_PICTURE_NOT_HERE::raise)
                .id();
    }

    /**
     * Whether a question sits in a catalog of the station that the station made public.
     */
    private boolean isPublicQuestionOf(int stationId, int questionId) {
        return catalogs.findQuestionById(questionId)
                .map(QuizQuestion::catalogId)
                .flatMap(catalogs::findById)
                .filter(catalog -> catalog.stationId() == stationId && catalog.publicRender())
                .isPresent();
    }

    /**
     * The main picture of a question in one of the station's public catalogs.
     *
     * @param stationId the station, as {@link #resolvePictureStation} found it
     * @param size      the requested width variant, the original when that variant is missing
     */
    public MediaContent questionImage(int stationId, int questionId, int size) {
        if (!isPublicQuestionOf(stationId, questionId)) throw QuizRefusal.QUIZ_PICTURE_NOT_HERE.raise();
        return questionImages.read(stationId, questionId, size).orElseThrow(QuizRefusal.QUIZ_PICTURE_NOT_HERE::raise);
    }

    /**
     * A further picture of a question in one of the station's public catalogs.
     *
     * @param stationId the station, as {@link #resolvePictureStation} found it
     * @param size      the requested width variant, the original when that variant is missing
     */
    public MediaContent questionPicture(int stationId, UUID pictureKey, int size) {
        var picture = questionPictures
                .findInStation(pictureKey, stationId)
                .filter(found -> isPublicQuestionOf(stationId, found.questionId()))
                .orElseThrow(QuizRefusal.QUIZ_PICTURE_NOT_HERE::raise);
        return questionPictures
                .read(stationId, picture.key(), size)
                .orElseThrow(QuizRefusal.QUIZ_PICTURE_NOT_HERE::raise);
    }

    /**
     * The catalogs the station made public.
     */
    public List<PublicQuizCatalog> catalogs(UUID stationUid) {
        return catalogs.findPublicByStation(station(stationUid).id()).stream()
                .map(c -> new PublicQuizCatalog(c.id(), c.name(), c.description()))
                .toList();
    }

    /**
     * One question picked at random from the named public catalogs of the station.
     *
     * @param catalogIds the catalogs to pick from; any that is not public is passed over
     */
    public PublicQuizQuestion randomQuestion(UUID stationUid, List<Integer> catalogIds) {
        if (catalogIds.isEmpty()) throw QuizRefusal.PUBLIC_QUIZ_CATALOGS_EMPTY.raise();
        var picked = catalogs.findRandomPublicQuestion(station(stationUid).id(), catalogIds)
                .orElseThrow(QuizRefusal.PUBLIC_QUIZ_NO_QUESTION_HERE::raise);
        return new PublicQuizQuestion(
                picked.id(),
                picked.quizQuestionType(),
                picked.title(),
                picked.description(),
                picked.imageUrl(),
                picked.config(),
                picked.explanation());
    }

    /**
     * Public catalog shape: only the bits the editor's catalog picker needs. No question counts,
     * no audit fields.
     */
    public record PublicQuizCatalog(int id, String name, String description) {}

    /**
     * Single random question payload. The {@code config} node intentionally carries every field
     * the question type uses, including the {@code correct} marker on options: the teaser reveals
     * the answer on click, so the client legitimately needs it.
     */
    public record PublicQuizQuestion(
            int id,
            QuizQuestionType questionType,
            String title,
            String description,
            @Nullable String imageUrl,
            QuestionConfig config,
            String explanation) {}
}
