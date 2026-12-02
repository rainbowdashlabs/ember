/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.route.RemoteQuizRoutes;
import dev.chojo.ember.feature.quiz.route.RemoteQuizRoutes.RemoteQuizPicture;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * The pictures of the quiz questions a station shares with its partners.
 *
 * <p>A partner gets a picture only of a question in a catalog this station shares with it, drawn at
 * {@link #TRAVEL_SIDE} before it leaves. A missing picture, one of a catalog that is not shared and one
 * of a question outside the catalog named are refused alike, so a partner cannot count its way through
 * the pictures of catalogs it does not see.
 */
@Singleton
public class QuizPictureFederationService implements FederationServer {
    /** The longest side a picture is drawn at before it travels, the largest the questions show. */
    static final int TRAVEL_SIDE = 1024;

    private final QuizCatalogShareChecks shares;
    private final QuizQuestionService questionService;
    private final QuizQuestionImageService imageService;
    private final QuizQuestionPictureService pictureService;
    private final FederationTransport transport;

    @Inject
    public QuizPictureFederationService(
            QuizCatalogShareChecks shares,
            QuizQuestionService questionService,
            QuizQuestionImageService imageService,
            QuizQuestionPictureService pictureService,
            FederationTransport transport) {
        this.shares = shares;
        this.questionService = questionService;
        this.imageService = imageService;
        this.pictureService = pictureService;
        this.transport = transport;
    }

    @Override
    public void serveOn(FederationEndpoints endpoints) {
        endpoints.serve(
                RemoteQuizRoutes.GET_QUESTION_IMAGE,
                (partner, params, body) ->
                        serveQuestionImage(partner, params.integer("id"), params.integer("questionId")));
        endpoints.serve(
                RemoteQuizRoutes.GET_PICTURE,
                (partner, params, body) -> servePicture(partner, params.integer("id"), params.uuid("pictureKey")));
    }

    /**
     * The main picture of a question in a catalog this station shares with a partner.
     *
     * @param partner    the partnership the request arrived on
     * @param catalogId  the shared catalog
     * @param questionId the question of that catalog
     * @return the picture
     */
    public RemoteQuizPicture serveQuestionImage(ServingPartner partner, int catalogId, int questionId) {
        int stationId = partner.servingStationId();
        sharedQuestion(partner, catalogId, questionId);
        return travelling(imageService.read(stationId, questionId, TRAVEL_SIDE));
    }

    /**
     * A further picture of a question in a catalog this station shares with a partner.
     *
     * @param partner    the partnership the request arrived on
     * @param catalogId  the shared catalog
     * @param pictureKey the picture's key, as the question's config names it
     * @return the picture
     */
    public RemoteQuizPicture servePicture(ServingPartner partner, int catalogId, UUID pictureKey) {
        int stationId = partner.servingStationId();
        var picture = pictureService
                .findInStation(pictureKey, stationId)
                .orElseThrow(QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED::raise);
        sharedQuestion(partner, catalogId, picture.questionId());
        return travelling(pictureService.read(stationId, pictureKey, TRAVEL_SIDE));
    }

    /**
     * The main picture of a question of a partner's shared catalog, as sent.
     *
     * @param partner    the partner sharing the catalog
     * @param catalogId  the catalog's number at the partner
     * @param questionId the question's number at the partner
     * @return the picture's bytes
     */
    public byte[] fetchQuestionImage(FederationPartner partner, int catalogId, int questionId) {
        return decode(transport.get(
                partner, RemoteQuizRoutes.GET_QUESTION_IMAGE.at(catalogId, questionId), RemoteQuizPicture.class));
    }

    /**
     * A further picture of a question of a partner's shared catalog, as sent.
     *
     * @param partner    the partner sharing the catalog
     * @param catalogId  the catalog's number at the partner
     * @param pictureKey the picture's key at the partner
     * @return the picture's bytes
     */
    public byte[] fetchPicture(FederationPartner partner, int catalogId, UUID pictureKey) {
        return decode(transport.get(
                partner, RemoteQuizRoutes.GET_PICTURE.at(catalogId, pictureKey.toString()), RemoteQuizPicture.class));
    }

    private QuizQuestion sharedQuestion(ServingPartner partner, int catalogId, int questionId) {
        if (!shares.isSharedWith(partner, catalogId)) throw QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED.raise();
        return questionService
                .findQuestion(questionId)
                .filter(question -> question.catalogId() == catalogId)
                .orElseThrow(QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED::raise);
    }

    private static RemoteQuizPicture travelling(Optional<MediaContent> picture) {
        var found = picture.orElseThrow(QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED::raise);
        return new RemoteQuizPicture(found.contentType(), Base64.getEncoder().encodeToString(found.data()));
    }

    private static byte[] decode(RemoteQuizPicture picture) {
        try {
            return Base64.getDecoder().decode(picture.base64());
        } catch (IllegalArgumentException e) {
            throw QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED.raise();
        }
    }
}
