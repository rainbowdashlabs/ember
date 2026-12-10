/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federationgroup.service.GroupSignatures;
import dev.chojo.ember.feature.federationgroup.service.GroupSignaturesAccess;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.TestStationKeys;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.Executor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** What the tests of the group transport share: addresses, keys and an instance's pieces. */
final class GroupTransportTestKit {
    static final String HOST_URL = "https://93.184.216.34";
    static final String MEMBER_URL = "https://104.16.5.7:8443";

    static final FederationSigningService SIGNING = new FederationSigningService();
    /**
     * Membership signatures over a fresh key store. The store keeps decoded keys by station id, and test classes
     * reuse station ids in their own schemas, so a store kept across classes would sign with another schema's key.
     */
    static GroupSignatures signatures() {
        return new GroupSignatures(TestStationKeys.signer(), SIGNING);
    }

    private GroupTransportTestKit() {}

    /** The address an instance goes by. */
    static Api api(String baseUrl) {
        var api = new Api();
        try {
            var field = Api.class.getDeclaredField("baseUrl");
            field.setAccessible(true);
            field.set(api, baseUrl);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return api;
    }

    /** A key pair of a station that lives on no instance in this test. */
    static KeyPair rsa() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String encoded(KeyPair key) {
        return Base64.getEncoder().encodeToString(key.getPublic().getEncoded());
    }

    /** A membership statement signed with a key that belongs to no station here. */
    static String membershipOf(UUID groupUid, UUID stationUid, KeyPair key) {
        return SIGNING.signStatement(
                GroupSignaturesAccess.statement(groupUid, stationUid, encoded(key)), key.getPrivate());
    }

    /** Runs background work at once and keeps delayed work for the test to run. */
    static TaskScheduler inline() {
        var scheduler = mock(TaskScheduler.class);
        when(scheduler.background(anyString(), any())).thenAnswer(invocation -> {
            invocation.getArgument(1, Runnable.class).run();
            return true;
        });
        Executor direct = Runnable::run;
        when(scheduler.executor()).thenReturn(direct);
        return scheduler;
    }
}
