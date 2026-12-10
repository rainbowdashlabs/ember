/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.feature.federation.contract.FederationContractBinder;
import dev.chojo.ember.feature.federation.contract.FederationEndpoint;
import dev.chojo.ember.feature.federation.contract.FederationSurface;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Server-to-server quiz endpoints. Serves this station's shared catalogs to a federation partner
 * whose RSA signature {@code AccessManager} already verified, through the serving functions of
 * {@code QuizFederationService}.
 */
@Singleton
public class RemoteQuizRoutes implements Routes {

    public static final FederationEndpoint BROWSE_CATALOGS = FederationEndpoint.getList(
            FederationSurface.QUIZ_SHARE, "/remote/quiz/catalogs", RemoteCatalogSummary.class);
    public static final FederationEndpoint GET_CATALOG = FederationEndpoint.get(
            FederationSurface.QUIZ_SHARE, "/remote/quiz/catalogs/{id}", RemoteCatalogDetail.class);

    public static final FederationEndpoint GET_QUESTION_IMAGE = FederationEndpoint.get(
            FederationSurface.QUIZ_SHARE,
            "/remote/quiz/catalogs/{id}/questions/{questionId}/image",
            RemoteQuizPicture.class);
    public static final FederationEndpoint GET_PICTURE = FederationEndpoint.get(
            FederationSurface.QUIZ_SHARE, "/remote/quiz/catalogs/{id}/pictures/{pictureKey}", RemoteQuizPicture.class);

    public static final List<FederationEndpoint> CONTRACT =
            List.of(BROWSE_CATALOGS, GET_CATALOG, GET_QUESTION_IMAGE, GET_PICTURE);

    private final FederationEndpoints endpoints;

    @Inject
    public RemoteQuizRoutes(FederationEndpoints endpoints) {
        this.endpoints = endpoints;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        FederationContractBinder.register(routes, prefix, CONTRACT, endpoints, binder -> binder.serve(BROWSE_CATALOGS)
                .serve(GET_CATALOG)
                .serve(GET_QUESTION_IMAGE)
                .serve(GET_PICTURE));
    }

    /**
     * A shared catalog as a partner's list shows it.
     *
     * @param viaGroups the uids of the federation groups the share is aimed at that hold the pair with the
     *                  partner, also where the share targets the partner directly; empty for a share with every
     *                  partner; null from a partner that does not send it yet
     */
    public record RemoteCatalogSummary(
            int id,
            String name,
            String description,
            String updatedAt,
            @Nullable List<UUID> viaGroups) {}

    /**
     * A shared catalog with its categories, its questions and the further pictures of those questions.
     *
     * @param pictures the further pictures, each naming its question; null from a partner that does not
     *                 send them yet, which is read as none
     */
    public record RemoteCatalogDetail(
            QuizCatalog catalog,
            List<QuizCategory> categories,
            List<QuizQuestion> questions,
            @Nullable List<QuizQuestionPicture> pictures) {

        public List<QuizQuestionPicture> picturesOrNone() {
            return pictures != null ? pictures : List.of();
        }
    }

    /**
     * A question's picture on its way to a partner, drawn at the size a partner keeps.
     *
     * @param mimeType the picture's type
     * @param base64   the picture
     */
    public record RemoteQuizPicture(String mimeType, String base64) {}
}
