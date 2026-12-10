/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.events.FederationGroupDissolved;
import dev.chojo.ember.event.events.FederationGroupHostChanged;
import dev.chojo.ember.event.events.FederationGroupRemoved;
import dev.chojo.ember.event.events.FederationGroupRequestAnswered;
import dev.chojo.ember.event.events.FederationGroupRequestReceived;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

/**
 * The notifications about federation groups go to whoever manages the federation of the station concerned, with
 * the group's name and a link to the group or to the station's groups.
 */
class FederationGroupHandlersTest {
    private static final int STATION = 6;
    private static final UUID GROUP = UUID.fromString("8a0c1f5e-3f4c-4b6f-9a51-0d1e2f3a4b5c");

    private Notifier notifier;

    @BeforeEach
    void setup() {
        notifier = mock(Notifier.class);
    }

    private NotificationData told(NotificationType type) {
        var data = ArgumentCaptor.forClass(NotificationData.class);
        verify(notifier)
                .notify(
                        eq(StationAudience.holders(STATION, StationPermission.STATION_FEDERATION)),
                        eq(type),
                        data.capture(),
                        eq(Delivery.EVERY_TIME));
        reset(notifier);
        return data.getValue();
    }

    @Test
    void managersLearnOfARequestToJoinWithALinkToTheGroup() {
        var handler = new FederationGroupRequestReceivedHandler(notifier);
        assertEquals(FederationGroupRequestReceived.class, handler.eventType());

        handler.handle(new FederationGroupRequestReceived(STATION, GROUP, "Kreisverbund", "Wache Fern"));

        var data = told(NotificationType.FEDERATION_GROUP_REQUEST_RECEIVED);
        assertEquals(
                new NotificationParams.FederationGroupRequestReceived("Kreisverbund", "Wache Fern"), data.params());
        assertEquals("station-federation-group", data.link().route());
        assertEquals(GROUP.toString(), data.link().routeParams().get("uid"));
    }

    @Test
    void theAskingStationLearnsWhichAnswerItGot() {
        var handler = new FederationGroupRequestAnsweredHandler(notifier);
        assertEquals(FederationGroupRequestAnswered.class, handler.eventType());

        handler.handle(new FederationGroupRequestAnswered(STATION, GROUP, "Kreisverbund", true));
        assertEquals(
                "station-federation-group",
                told(NotificationType.FEDERATION_GROUP_REQUEST_ACCEPTED).link().route());

        handler.handle(new FederationGroupRequestAnswered(STATION, GROUP, "Kreisverbund", false));
        assertEquals(
                "station-federation-groups",
                told(NotificationType.FEDERATION_GROUP_REQUEST_DECLINED).link().route());
    }

    @Test
    void aRemovedStationAndTheMembersOfADissolvedGroupLearnOfIt() {
        var removed = new FederationGroupRemovedHandler(notifier);
        var dissolved = new FederationGroupDissolvedHandler(notifier);
        assertEquals(FederationGroupRemoved.class, removed.eventType());
        assertEquals(FederationGroupDissolved.class, dissolved.eventType());

        removed.handle(new FederationGroupRemoved(STATION, "Kreisverbund"));
        assertEquals(
                new NotificationParams.FederationGroupNotice("Kreisverbund"),
                told(NotificationType.FEDERATION_GROUP_REMOVED).params());

        dissolved.handle(new FederationGroupDissolved(STATION, "Kreisverbund"));
        assertEquals(
                "station-federation-groups",
                told(NotificationType.FEDERATION_GROUP_DISSOLVED).link().route());
    }

    @Test
    void membersLearnWhichStationHostsTheGroupNow() {
        var handler = new FederationGroupHostChangedHandler(notifier);
        assertEquals(FederationGroupHostChanged.class, handler.eventType());

        handler.handle(new FederationGroupHostChanged(STATION, GROUP, "Kreisverbund", "Wache Neu"));

        assertEquals(
                new NotificationParams.FederationGroupHostChanged("Kreisverbund", "Wache Neu"),
                told(NotificationType.FEDERATION_GROUP_HOST_CHANGED).params());
    }
}
