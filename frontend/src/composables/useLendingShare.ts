/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, toValue, type ComputedRef, type MaybeRefOrGetter} from 'vue'
import {useI18n} from 'vue-i18n'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {useSession} from '@/composables/useSession'
import {LendingAudience, ShareGrant, ShareScope, StationModule, StationPermission, type ShareSetting} from '@/api/generated/schema'

/**
 * Whether the sharing controls belong on this screen at all, and how the current setting reads.
 *
 * <p>Four questions decide whether they are shown, and all four have to be yes. The station lends at
 * all, which it does not while its lending is switched off. Only somebody who
 * may manage lending decides what goes out; only a station lends, so the same inventory screens
 * shown for an association name no lending route and offer nothing; and only gear the station owns
 * can be offered, so a screen standing on somebody else's gear shows no control rather than a
 * control that would be refused.
 *
 * @param lendable whether the gear this screen stands on is the station's to lend, where the screen
 *                 knows. Screens that cannot be about somebody else's gear leave it out.
 */
export function useLendingShare(lendable?: MaybeRefOrGetter<boolean>): {
    visible: ComputedRef<boolean>
    stateLabel: (setting: ShareSetting | null | undefined, audience?: LendingAudience) => string
} {
    const routes = useInventoryRoutes()
    const {hasPermission, isModuleEnabled} = useSession()
    const {t} = useI18n()

    const visible = computed(() =>
        Boolean(routes.lendingShares)
        && isModuleEnabled(StationModule.INVENTORY_LENDING)
        && hasPermission(StationPermission.INVENTORY_LENDING_MANAGER)
        && toValue(lendable) !== false,
    )

    /** How the rule of one level reads; the partner level unless another is named. */
    function stateLabel(setting: ShareSetting | null | undefined, audience: LendingAudience = LendingAudience.PARTNERS): string {
        if (!setting?.shared) return t('lendingShare.stateUnshared')
        if (setting.grant === ShareGrant.WITHHOLD) return t('lendingShare.stateWithheld')
        if (setting.scope === ShareScope.SPECIFIC) return t('lendingShare.stateNamedPartners')
        if (audience === LendingAudience.MEMBERS) return t('lendingShare.stateAllMembers')
        if (audience === LendingAudience.PUBLIC) return t('lendingShare.stateAllPublic')
        return t('lendingShare.stateAllPartners')
    }

    return {visible, stateLabel}
}
