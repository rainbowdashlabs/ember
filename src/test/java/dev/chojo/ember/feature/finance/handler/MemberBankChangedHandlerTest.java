/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.events.MemberBankChanged;
import dev.chojo.ember.feature.finance.service.ReimbursementHandlers;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A member's bank details changed by somebody who keeps the books are told to the household and the other bookkeepers. */
class MemberBankChangedHandlerTest {
    private static final int STATION = 23;
    private static final int MEMBER = 4;
    private static final int ACTOR = 7;

    private final Notifier notifier = mock(Notifier.class);
    private final ReimbursementHandlers handlers = mock(ReimbursementHandlers.class);
    private final MemberNameResolver names = mock(MemberNameResolver.class);

    /**
     * The member, their guardians and every bookkeeper of a whole account hear of it, the one who changed the details
     * does not; the IBAN shows masked, and a removal reads without one.
     */
    @Test
    void theHouseholdAndTheOtherBookkeepersAreTold() {
        when(handlers.bookkeepers(STATION)).thenReturn(Map.of(1, List.of(ACTOR, 9), 2, List.of(11)));
        when(names.called(MEMBER)).thenReturn("Mia Member");
        var handler = new MemberBankChangedHandler(notifier, handlers, () -> names);

        handler.handle(new MemberBankChanged(STATION, MEMBER, ACTOR, "Kurt Keeper", "…3000"));

        var data = ArgumentCaptor.forClass(NotificationData.class);
        var audience = StationAudience.household(List.of(MEMBER))
                .and(StationAudience.members(Set.of(ACTOR, 9, 11)))
                .except(ACTOR);
        verify(notifier)
                .notify(
                        eq(audience),
                        eq(NotificationType.FINANCE_BANK_CHANGED),
                        data.capture(),
                        eq(Delivery.EVERY_TIME));
        assertEquals(
                new NotificationParams.BankChanged("Mia Member", "Kurt Keeper", "…3000"),
                data.getValue().params());
        assertNull(data.getValue().params().variant());
        assertEquals("REMOVED", new NotificationParams.BankChanged("Mia Member", "Kurt Keeper", null).variant());
    }
}
