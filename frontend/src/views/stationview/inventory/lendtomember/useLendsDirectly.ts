/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, type ComputedRef} from 'vue'
import {StationModule, StationPermission} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'

/** Whether whoever is signed in may lend the station's gear directly, to a member or to a guest. */
export function useLendsDirectly(): ComputedRef<boolean> {
    const {hasPermission, isModuleEnabled} = useSession()
    return computed(() => hasPermission(StationPermission.INVENTORY_LENDING_MANAGER) && isModuleEnabled(StationModule.INVENTORY_LENDING))
}
