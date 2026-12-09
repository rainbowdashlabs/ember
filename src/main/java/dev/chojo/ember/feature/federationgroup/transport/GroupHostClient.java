/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.service.OutboundHttp;
import dev.chojo.ember.feature.federation.service.OutboundHttp.JsonPost;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;

/**
 * Carries the calls about federation groups between instances: a member's calls to the host, and the host's
 * rosters to the member instances.
 *
 * <p>A refusal the other side names comes back as that refusal, so a station sees why the host turned it
 * away. No answer, or one that cannot be read, is {@link FederationRefusal#GROUP_HOST_UNREACHABLE}.
 */
@Singleton
public class GroupHostClient {
    /** Where a station calls the instance hosting a group, below the API prefix. */
    public static final String CALL = "/public/federation-groups/call";

    /** Where a host hands a member instance a roster, below the API prefix. */
    public static final String ROSTER = "/public/federation-groups/roster";

    private static final Logger log = LoggerFactory.getLogger(GroupHostClient.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final OutboundHttp outbound;
    private final JsonMapper mapper = OutboundHttp.lenientMapper();

    @Inject
    public GroupHostClient(OutboundHttp outbound) {
        this.outbound = outbound;
    }

    /**
     * Sends a call to the instance hosting the group.
     *
     * @param hostBaseUrl where the host is reached
     * @param call        the signed call
     * @return what the host answered
     */
    public GroupAnswer call(String hostBaseUrl, GroupCall call) {
        String url = OutboundHttp.join(hostBaseUrl, "/api/v1" + CALL);
        return switch (outbound.postJson(url, mapper.writeValueAsString(call), TIMEOUT)) {
            case JsonPost.Answered answered when answered.status() >= 200 && answered.status() < 300 -> read(answered);
            case JsonPost.Answered answered -> throw refusalIn(answered);
            case JsonPost.Failed failed -> {
                log.warn(
                        "A call about federation group {} did not reach {}: {}",
                        call.groupUid(),
                        url,
                        failed.failure());
                throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
            }
        };
    }

    /** How handing over a roster ended. */
    public enum Delivery {
        /** The member instance took it. */
        TAKEN,
        /** The member instance refused it; handing it over again changes nothing. */
        REFUSED,
        /** No answer, or a failure on the other side that may pass. */
        FAILED
    }

    /**
     * Hands a member instance a roster.
     *
     * @param baseUrl where the member instance is reached
     * @param roster  the sealed roster
     * @return how it ended
     */
    public Delivery deliver(String baseUrl, SignedRoster roster) {
        String url = OutboundHttp.join(baseUrl, "/api/v1" + ROSTER);
        return switch (outbound.postJson(url, mapper.writeValueAsString(roster), TIMEOUT)) {
            case JsonPost.Answered answered when answered.status() >= 200 && answered.status() < 300 -> Delivery.TAKEN;
            case JsonPost.Answered answered
            when answered.status() >= 500 -> {
                log.warn("{} failed to take a roster: {}", url, answered.status());
                yield Delivery.FAILED;
            }
            case JsonPost.Answered answered -> {
                log.warn("{} refused a roster: {}", url, answered.status());
                yield Delivery.REFUSED;
            }
            case JsonPost.Failed failed -> {
                log.warn("A roster did not reach {}: {}", url, failed.failure());
                yield Delivery.FAILED;
            }
        };
    }

    /**
     * Hands a group to its new host.
     *
     * @param baseUrl  where the new host's instance is reached
     * @param transfer the group and the roster that hands it over
     * @return the new host's word that it took the group
     */
    public TransferTaken transfer(String baseUrl, GroupTransfer transfer) {
        String url = OutboundHttp.join(baseUrl, "/api/v1" + GroupHandovers.HANDOVER);
        return switch (outbound.postJson(url, mapper.writeValueAsString(transfer), TIMEOUT)) {
            case JsonPost.Answered answered
            when answered.status() >= 200 && answered.status() < 300 -> {
                try {
                    yield mapper.readValue(answered.body(), TransferTaken.class);
                } catch (RuntimeException e) {
                    throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
                }
            }
            case JsonPost.Answered answered when answered.status() >= 500 -> throw refusalIn(answered);
            case JsonPost.Answered answered -> {
                var refused = refusalIn(answered);
                if (refused instanceof RefusalResponse response
                        && response.refusal() == FederationRefusal.GROUP_HOST_UNREACHABLE) {
                    throw FederationRefusal.GROUP_HANDOVER_NOT_TAKEN.raise();
                }
                throw refused;
            }
            case JsonPost.Failed failed -> {
                log.warn("A group did not reach its new host at {}: {}", url, failed.failure());
                throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
            }
        };
    }

    /**
     * Asks another instance to confirm a group pair with one of its stations.
     *
     * @param baseUrl where that instance is reached
     * @param request the signed request
     * @return the confirmation, or empty when it was refused or did not come
     */
    public Optional<PairConfirmed> confirm(String baseUrl, PairConfirmation request) {
        String url = OutboundHttp.join(baseUrl, "/api/v1" + GroupPairConfirmer.CONFIRM);
        return switch (outbound.postJson(url, mapper.writeValueAsString(request), TIMEOUT)) {
            case JsonPost.Answered answered
            when answered.status() >= 200 && answered.status() < 300 -> {
                try {
                    yield Optional.ofNullable(mapper.readValue(answered.body(), PairConfirmed.class));
                } catch (RuntimeException e) {
                    log.warn("The confirmation of a group pair from {} could not be read", url);
                    yield Optional.empty();
                }
            }
            case JsonPost.Answered answered -> {
                log.info("{} did not confirm a group pair yet: {}", url, answered.status());
                yield Optional.empty();
            }
            case JsonPost.Failed failed -> {
                log.warn("A request to confirm a group pair did not reach {}: {}", url, failed.failure());
                yield Optional.empty();
            }
        };
    }

    private GroupAnswer read(JsonPost.Answered answered) {
        try {
            return mapper.readValue(answered.body(), GroupAnswer.class);
        } catch (RuntimeException e) {
            log.warn("The answer of a federation group host could not be read");
            throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        }
    }

    private RuntimeException refusalIn(JsonPost.Answered answered) {
        try {
            var body = mapper.readTree(answered.body());
            String code = body.path("code").asString();
            var detail = body.path("detail");
            String text = "TEXT".equals(detail.path("kind").asString(""))
                    ? detail.path("text").asString(null)
                    : null;
            var refusal = FederationRefusal.byCode(code).orElse(FederationRefusal.GROUP_HOST_UNREACHABLE);
            return text == null || refusal == FederationRefusal.GROUP_HOST_UNREACHABLE
                    ? refusal.raise()
                    : refusal.raise(text);
        } catch (RuntimeException notJson) {
            return FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        }
    }
}
