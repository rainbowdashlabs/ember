/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StepUpCategory;
import dev.chojo.ember.api.auth.StepUpGuard;
import dev.chojo.ember.feature.lending.entity.AgreementSignature;
import dev.chojo.ember.feature.lending.service.WitnessedAgreements;
import dev.chojo.ember.feature.lending.service.WitnessedAgreements.WitnessedLoan;
import dev.chojo.ember.feature.lending.service.WitnessedAgreements.WitnessedSigning;
import dev.chojo.ember.feature.media.route.MediaResponses;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * A guest signing the rental agreement of their loan on site, on the device of a lending manager or of a member who
 * collects signatures in person. The witness confirms each signature with a step-up given just now at this device and
 * spent on it ({@link StepUpGuard#spendLocalProof}), so a proof from earlier in the session never stands in for it.
 */
@Singleton
public class WitnessedLoanSigningRoutes implements Routes {

    private final WitnessedAgreements agreements;
    private final StepUpGuard stepUp;

    @Inject
    public WitnessedLoanSigningRoutes(WitnessedAgreements agreements, StepUpGuard stepUp) {
        this.agreements = agreements;
        this.stepUp = stepUp;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/signing/witness/loans/{loanId}";
        routes.get(
                base,
                this::loan,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationPermission.DOCUMENT_SIGN_OTHERS,
                StationModule.INVENTORY_RENTAL);
        routes.get(
                base + "/agreement",
                this::agreement,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationPermission.DOCUMENT_SIGN_OTHERS,
                StationModule.INVENTORY_RENTAL);
        routes.post(
                base + "/signature",
                this::sign,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationPermission.DOCUMENT_SIGN_OTHERS,
                StationModule.INVENTORY_RENTAL);
    }

    @OpenApi(
            path = "/api/v1/signing/witness/loans/{loanId}",
            methods = HttpMethod.GET,
            summary = "A guest loan with its rental agreement, for the guest to sign on site",
            tags = {"Signing"},
            pathParams = @OpenApiParam(name = "loanId", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = WitnessedLoan.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void loan(Context ctx) {
        ctx.json(agreements.loan(StationSession.from(ctx).stationId(), pathInt(ctx, "loanId")));
    }

    @OpenApi(
            path = "/api/v1/signing/witness/loans/{loanId}/agreement",
            methods = HttpMethod.GET,
            summary = "The rental agreement of a guest loan, for the guest to read on site before signing",
            tags = {"Signing"},
            pathParams = @OpenApiParam(name = "loanId", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void agreement(Context ctx) {
        var file = agreements.agreementFile(StationSession.from(ctx).stationId(), pathInt(ctx, "loanId"));
        MediaResponses.send(ctx, file.content(), file.fileName());
    }

    @OpenApi(
            path = "/api/v1/signing/witness/loans/{loanId}/signature",
            methods = HttpMethod.POST,
            summary = "Records the guest's signature on the rental agreement, given in front of the reader",
            description = "The reader confirms with a step-up given just now that the guest signed in front of them;"
                    + " the proof is spent on this signature, which is recorded with the reader as witness, and the"
                    + " agreement is sealed.",
            tags = {"Signing"},
            pathParams = @OpenApiParam(name = "loanId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = WitnessedSigning.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgreementSignature.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "401", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void sign(Context ctx) {
        var session = StationSession.from(ctx);
        int loanId = pathInt(ctx, "loanId");
        var signing = SignatureBodies.read(ctx, WitnessedSigning.class);
        stepUp.spendLocalProof(session.user(), StepUpCategory.WITNESS_SIGNING);
        ctx.json(agreements.sign(session.stationId(), loanId, session.member().id(), ctx.ip(), signing));
    }
}
