/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.StationModuleEnabled;
import dev.chojo.ember.feature.finance.service.FinanceOnboardingService;
import dev.chojo.ember.feature.station.entity.StationModule;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Grants a station's Team type to request reimbursements the first time the station switches finance on. Any other
 * module switched on is none of its business.
 */
@Singleton
public class FinanceSwitchedOnHandler implements DomainEventHandler<StationModuleEnabled> {
    private final Provider<FinanceOnboardingService> onboarding;

    /**
     * Creates the handler.
     *
     * @param onboarding the grant, asked for when finance is switched on, the way the other handlers ask for their
     *                   services
     */
    @Inject
    public FinanceSwitchedOnHandler(Provider<FinanceOnboardingService> onboarding) {
        this.onboarding = onboarding;
    }

    @Override
    public Class<StationModuleEnabled> eventType() {
        return StationModuleEnabled.class;
    }

    @Override
    public void handle(StationModuleEnabled event) {
        if (event.module() != StationModule.FINANCE) return;
        onboarding.get().switchedOn(event.stationId());
    }
}
