/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, type ComputedRef} from 'vue'
import {useRoute} from 'vue-router'
import {localFinanceSource, partnerFinanceSource, type FinanceSource} from '@/components/finance/financeSource'

/**
 * Where the finances of a page come from, as its route names them: an account a partner station shares, under a
 * route with the partner station and the account, or the station's own finances otherwise.
 */
export function useFinanceSource(): ComputedRef<FinanceSource> {
    const route = useRoute()
    return computed(() => route.params.stationUid
        ? partnerFinanceSource(String(route.params.stationUid), String(route.params.accountUid))
        : localFinanceSource())
}
