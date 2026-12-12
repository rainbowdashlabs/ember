/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.RateLimits;
import dev.chojo.ember.api.RouteSupport;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.auth.StationFree;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocument;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductDetail;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductList;
import dev.chojo.ember.feature.federation.service.LendingDays;
import dev.chojo.ember.feature.lending.service.GuestRentalService;
import dev.chojo.ember.feature.lending.service.GuestRentalService.GuestChange;
import dev.chojo.ember.feature.lending.service.GuestRentalService.GuestMessage;
import dev.chojo.ember.feature.lending.service.GuestRentalService.GuestRentalView;
import dev.chojo.ember.feature.lending.service.PublicCatalogService;
import dev.chojo.ember.feature.lending.service.PublicCatalogService.AvailabilityDay;
import dev.chojo.ember.feature.lending.service.PublicRentalRateLimiter;
import dev.chojo.ember.feature.lending.service.PublicRentalService;
import dev.chojo.ember.feature.lending.service.PublicRentalService.PublicEstimate;
import dev.chojo.ember.feature.lending.service.PublicRentalService.PublicTerms;
import dev.chojo.ember.feature.lending.service.PublicRentalService.RentalAsk;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.feature.lending.service.RentalAgreements.GuestAgreementView;
import dev.chojo.ember.feature.lending.service.RentalAgreements.GuestSigning;
import dev.chojo.ember.feature.media.route.MediaResponses;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A station's public rental as anyone sees it, without logging in: the gear it rents out, its prices and whether
 * it is free. Every route answers only for a station whose rental is open, and every number is capped.
 */
@Singleton
public class PublicRentalRoutes implements Routes {
    private static final String STATION = "/public/station/{stationUid}/rental";

    private final PublicCatalogService catalog;
    private final PublicRentalRateLimiter limiter;
    private final PublicRentalService requests;
    private final GuestRentalService guests;
    private final RentalAgreements agreements;

    @Inject
    public PublicRentalRoutes(
            PublicCatalogService catalog,
            PublicRentalRateLimiter limiter,
            PublicRentalService requests,
            GuestRentalService guests,
            RentalAgreements agreements) {
        this.catalog = catalog;
        this.limiter = limiter;
        this.requests = requests;
        this.guests = guests;
        this.agreements = agreements;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + STATION + "/products", this::listProducts);
        routes.get(prefix + STATION + "/products/{inventoryId}", this::product);
        routes.get(prefix + STATION + "/products/{inventoryId}/days", this::productDays);
        routes.get(prefix + STATION + "/products/{inventoryId}/documents", this::documents);
        routes.get(prefix + STATION + "/products/{inventoryId}/documents/{documentId}/file", this::documentFile);
        routes.get(prefix + STATION + "/pictures/{pictureKey}", this::picture);
        routes.get(prefix + STATION + "/availability", this::availability);
        routes.get(prefix + STATION + "/embed-origins", this::embedOrigins);
        routes.post(prefix + STATION + "/requests", this::sendRequest);
        routes.get(prefix + STATION + "/terms", this::terms);
        routes.get(prefix + STATION + "/estimate", this::estimate);
        routes.post(prefix + "/public/rental/{token}/confirmed", this::confirm);
        routes.get(prefix + "/public/rental/{token}", this::guestView);
        routes.put(prefix + "/public/rental/{token}", this::guestChange);
        routes.post(prefix + "/public/rental/{token}/withdrawn", this::guestWithdraw);
        routes.get(prefix + "/public/rental/{token}/messages", this::guestMessages);
        routes.post(prefix + "/public/rental/{token}/messages", this::guestSendMessage);
        routes.get(prefix + "/public/rental/{token}/documents", this::guestDocuments);
        routes.get(prefix + "/public/rental/{token}/documents/{attachmentId}/file", this::guestDocumentFile);
        routes.post(prefix + "/public/rental/{token}/data-deleted", this::guestDeleteData);
        routes.get(prefix + "/public/rental/{token}/agreement", this::guestAgreement);
        routes.get(prefix + "/public/rental/{token}/agreement/file", this::guestAgreementFile);
        routes.post(prefix + "/public/rental/{token}/agreement/signature", this::guestSignAgreement);
    }

    private int resolveStation(Context ctx) {
        return catalog.openStation(ctx.pathParam("stationUid"));
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/products",
            methods = HttpMethod.GET,
            summary = "What the station rents out to the public, one product per inventory, with the public prices",
            pathParams = @OpenApiParam(name = "stationUid", required = true),
            queryParams = {
                @OpenApiParam(name = "q", description = "Search over names and descriptions"),
                @OpenApiParam(name = "from", description = "First day wanted, yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Last day wanted, yyyy-MM-dd")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProductList.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void listProducts(Context ctx) {
        int stationId = resolveStation(ctx);
        limitCounting(ctx, day(ctx, "from"));
        ctx.json(catalog.products(stationId, ctx.queryParam("q"), day(ctx, "from"), day(ctx, "to")));
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/products/{inventoryId}",
            methods = HttpMethod.GET,
            summary = "One product the station rents out, with its kinds, pieces, sets and the public prices",
            pathParams = {
                @OpenApiParam(name = "stationUid", required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true)
            },
            queryParams = {
                @OpenApiParam(name = "from", description = "First day wanted, yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Last day wanted, yyyy-MM-dd")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProductDetail.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void product(Context ctx) {
        int stationId = resolveStation(ctx);
        limitCounting(ctx, day(ctx, "from"));
        ctx.json(
                catalog.product(stationId, RouteSupport.pathInt(ctx, "inventoryId"), day(ctx, "from"), day(ctx, "to")));
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/products/{inventoryId}/days",
            methods = HttpMethod.GET,
            summary = "Whether a product the station rents out is free on each day of a month, every count capped",
            pathParams = {
                @OpenApiParam(name = "stationUid", required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true)
            },
            queryParams = {
                @OpenApiParam(name = "month", required = true, description = "The month, yyyy-MM"),
                @OpenApiParam(name = "itemId", type = Integer.class, description = "One single piece")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteProductDays.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void productDays(Context ctx) {
        int stationId = resolveStation(ctx);
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryAvailability(ctx.ip()));
        ctx.json(catalog.days(
                stationId, RouteSupport.pathInt(ctx, "inventoryId"), ctx.queryParam("month"), itemParam(ctx)));
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/pictures/{pictureKey}",
            methods = HttpMethod.GET,
            summary = "A photo of gear the station rents out",
            pathParams = {
                @OpenApiParam(name = "stationUid", required = true),
                @OpenApiParam(name = "pictureKey", type = UUID.class, required = true)
            },
            queryParams = @OpenApiParam(name = "size", type = Integer.class, description = "Side in pixels"),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void picture(Context ctx) {
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        var photo = catalog.picture(
                resolveStation(ctx), RouteSupport.pathUuid(ctx, "pictureKey").toString(), size);
        ctx.contentType(photo.contentType());
        ctx.result(photo.data());
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/products/{inventoryId}/documents",
            methods = HttpMethod.GET,
            summary = "The documents the station shows the public with a product",
            pathParams = {
                @OpenApiParam(name = "stationUid", required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteLendingDocument[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documents(Context ctx) {
        ctx.json(catalog.documents(resolveStation(ctx), RouteSupport.pathInt(ctx, "inventoryId")).stream()
                .map(RemoteLendingDocument::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/products/{inventoryId}/documents/{documentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document the station shows the public with a product",
            pathParams = {
                @OpenApiParam(name = "stationUid", required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "documentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documentFile(Context ctx) {
        var file = catalog.document(
                resolveStation(ctx), RouteSupport.pathInt(ctx, "inventoryId"), RouteSupport.pathInt(ctx, "documentId"));
        MediaResponses.send(ctx, file.content(), file.fileName());
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/availability",
            methods = HttpMethod.GET,
            summary = "Whether the rows asked for fit on each day a guest may ask for, every number capped",
            pathParams = @OpenApiParam(name = "stationUid", required = true),
            queryParams = {
                @OpenApiParam(name = "from", required = true, description = "First day, yyyy-MM-dd"),
                @OpenApiParam(name = "to", required = true, description = "Last day, at most 62 days on, yyyy-MM-dd"),
                @OpenApiParam(
                        name = "lines",
                        required = true,
                        description = "Rows and counts, such as art-12:3,item-7:1,set-4:1,inventory-9:2")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AvailabilityDay[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void availability(Context ctx) {
        int stationId = resolveStation(ctx);
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryAvailability(ctx.ip()));
        ctx.json(catalog.availability(stationId, day(ctx, "from"), day(ctx, "to"), ctx.queryParam("lines")));
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/embed-origins",
            methods = HttpMethod.GET,
            summary = "The sites the station allows to show its rental in a frame",
            description = "Read by the page server to set the frame ancestors of the embedded rental pages.",
            pathParams = @OpenApiParam(name = "stationUid", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = EmbedOrigins.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void embedOrigins(Context ctx) {
        ctx.json(new EmbedOrigins(catalog.embedOrigins(resolveStation(ctx))));
    }

    /**
     * The sites a station allows to frame its rental pages.
     *
     * @param origins each site as scheme, host and port, such as {@code https://verein.example}
     */
    public record EmbedOrigins(List<String> origins) {}

    /**
     * Holds back a caller who counts the stock over chosen days too often: a question for days of its own is
     * counted against the same bucket as availability, while today's catalog, which every visitor opens, is not.
     */
    private void limitCounting(Context ctx, @Nullable LocalDate from) {
        if (from != null) RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryAvailability(ctx.ip()));
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/requests",
            methods = HttpMethod.POST,
            summary = "Sends a guest's rental request; it waits until the guest confirms it with the mailed link",
            pathParams = @OpenApiParam(name = "stationUid", required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RentalAsk.class)),
            responses = {
                @OpenApiResponse(status = "202"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void sendRequest(Context ctx) {
        int stationId = resolveStation(ctx);
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryRequest(ctx.ip(), stationId));
        requests.request(stationId, ctx.bodyAsClass(RentalAsk.class), ctx.ip());
        ctx.status(HttpStatus.ACCEPTED);
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/terms",
            methods = HttpMethod.GET,
            summary = "The rental terms, privacy notice, questions and bookable days a guest reads before asking",
            pathParams = @OpenApiParam(name = "stationUid", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = PublicTerms.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void terms(Context ctx) {
        ctx.json(requests.terms(resolveStation(ctx)));
    }

    @OpenApi(
            path = "/api/v1/public/station/{stationUid}/rental/estimate",
            methods = HttpMethod.GET,
            summary = "The price a guest can expect for rows and days, not binding",
            pathParams = @OpenApiParam(name = "stationUid", required = true),
            queryParams = {
                @OpenApiParam(name = "from", required = true, description = "First day, yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Last day, yyyy-MM-dd"),
                @OpenApiParam(
                        name = "lines",
                        required = true,
                        description = "Rows and counts, such as art-12:3,item-7:1")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = PublicEstimate.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void estimate(Context ctx) {
        int stationId = resolveStation(ctx);
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryAvailability(ctx.ip()));
        ctx.json(requests.estimate(stationId, day(ctx, "from"), day(ctx, "to"), ctx.queryParam("lines")));
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/confirmed",
            methods = HttpMethod.POST,
            summary = "Confirms a guest's rental request with the mailed link; confirming twice changes nothing",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request; the station follows from it")
    private void confirm(Context ctx) {
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryConfirm(ctx.ip()));
        requests.confirm(ctx.pathParam("token"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}",
            methods = HttpMethod.GET,
            summary = "The guest's request or loan as the guest reads it; reading changes nothing",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = GuestRentalView.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestView(Context ctx) {
        ctx.json(guests.view(token(ctx)));
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}",
            methods = HttpMethod.PUT,
            summary = "Changes days and lines of the guest's loan while the station has not answered it",
            pathParams = @OpenApiParam(name = "token", required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GuestChange.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestChange(Context ctx) {
        guests.change(token(ctx), ctx.bodyAsClass(GuestChange.class));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/withdrawn",
            methods = HttpMethod.POST,
            summary = "Withdraws the guest's request or loan before the gear is handed out",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestWithdraw(Context ctx) {
        guests.withdraw(token(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/messages",
            methods = HttpMethod.GET,
            summary = "The messages on the guest's loan, as the guest reads them",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = GuestMessage[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestMessages(Context ctx) {
        ctx.json(guests.messages(token(ctx)));
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/messages",
            methods = HttpMethod.POST,
            summary = "Writes a message to the station on the guest's loan",
            pathParams = @OpenApiParam(name = "token", required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GuestMessageText.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestSendMessage(Context ctx) {
        guests.sendMessage(token(ctx), ctx.bodyAsClass(GuestMessageText.class).text());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/documents",
            methods = HttpMethod.GET,
            summary = "The documents of the guest's loan while the gear is with them",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteLendingDocument[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestDocuments(Context ctx) {
        ctx.json(guests.documents(token(ctx)).stream()
                .map(RemoteLendingDocument::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/documents/{attachmentId}/file",
            methods = HttpMethod.GET,
            summary = "Downloads a document of the guest's loan",
            pathParams = {
                @OpenApiParam(name = "token", required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestDocumentFile(Context ctx) {
        var file = guests.document(token(ctx), RouteSupport.pathInt(ctx, "attachmentId"));
        MediaResponses.send(ctx, file.content(), file.fileName());
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/data-deleted",
            methods = HttpMethod.POST,
            summary = "Deletes the guest's data once nothing of theirs runs any more",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestDeleteData(Context ctx) {
        guests.deleteData(token(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * The rental agreement of the guest's loan.
     *
     * @param agreement the agreement, or null where the loan has none
     */
    public record GuestAgreementResponse(@Nullable GuestAgreementView agreement) {}

    @OpenApi(
            path = "/api/v1/public/rental/{token}/agreement",
            methods = HttpMethod.GET,
            summary = "The rental agreement of the guest's loan, and whether the guest may sign it now",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = GuestAgreementResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestAgreement(Context ctx) {
        ctx.json(new GuestAgreementResponse(agreements.forGuest(guests.loanOf(token(ctx)))));
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/agreement/file",
            methods = HttpMethod.GET,
            summary = "Downloads the rental agreement of the guest's loan, sealed with the signature once signed",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestAgreementFile(Context ctx) {
        var file = agreements.guestFile(guests.loanOf(token(ctx)));
        MediaResponses.send(ctx, file.content(), file.fileName());
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/agreement/signature",
            methods = HttpMethod.POST,
            summary = "Signs the rental agreement of the guest's loan with the drawn signature",
            description =
                    "The guest confirms the statement and gives the name to sign under. The confirmed mail address,"
                            + " the time and a hashed network address are kept as evidence, and the agreement is sealed.",
            pathParams = @OpenApiParam(name = "token", required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GuestSigning.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it")
    private void guestSignAgreement(Context ctx) {
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryConfirm(ctx.ip()));
        var loan = guests.loanOf(token(ctx));
        agreements.signAsGuest(loan, ctx.bodyAsClass(GuestSigning.class), ctx.ip());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /** The token of the link, after the caller passed the limit on calls by link. */
    private String token(Context ctx) {
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryManage(ctx.ip()));
        return ctx.pathParam("token");
    }

    /**
     * A message a guest writes.
     *
     * @param text the text
     */
    public record GuestMessageText(@Nullable String text) {}

    private static @Nullable LocalDate day(Context ctx, String name) {
        return LendingDays.parse(ctx.queryParam(name));
    }

    private static @Nullable Integer itemParam(Context ctx) {
        String value = ctx.queryParam("itemId");
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        }
    }
}
