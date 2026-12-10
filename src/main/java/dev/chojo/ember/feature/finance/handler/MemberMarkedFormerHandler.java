/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.MemberMarkedFormer;
import dev.chojo.ember.feature.finance.service.FinanceLeavers;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/** Hands a member marked former to the finances, which keep their mail address and notify the treasurers. */
@Singleton
public class MemberMarkedFormerHandler implements DomainEventHandler<MemberMarkedFormer> {
    private final Provider<FinanceLeavers> leavers;

    @Inject
    public MemberMarkedFormerHandler(Provider<FinanceLeavers> leavers) {
        this.leavers = leavers;
    }

    @Override
    public Class<MemberMarkedFormer> eventType() {
        return MemberMarkedFormer.class;
    }

    @Override
    public void handle(MemberMarkedFormer event) {
        leavers.get().memberLeft(event);
    }
}
