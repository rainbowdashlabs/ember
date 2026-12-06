/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, watch} from 'vue'
import type {FinanceSettingsResponse} from '@/api/generated/schema'
import {getFinanceSettings} from '@/api/finance'
import {financialYearLabel} from '@/components/finance/financialYear'
import {useAsyncLoader, type IsCurrentLoad} from '@/composables/useAsyncLoader'

/**
 * The financial year a budget plan shows: it reads the station's finance settings once, opens on the year running
 * today, and loads the plan again whenever the reader steps to another year. A load that a later step has
 * overtaken writes nothing, so a quick step through several years never leaves one year's budgets under another
 * year's name; the loader is handed the guard for its own writes.
 *
 * @param load reads what the page shows for a year, writing it only while the guard holds
 */
export function useBudgetYear(load: (year: number, isCurrent: IsCurrentLoad) => Promise<void>) {
    const settings = ref<FinanceSettingsResponse | null>(null)
    const year = ref(0)
    const startMonth = computed(() => settings.value?.yearStartMonth ?? 1)
    const yearLabel = computed(() => financialYearLabel(year.value, startMonth.value))
    const previousLabel = computed(() => financialYearLabel(year.value - 1, startMonth.value))

    const {loading, failure, reload} = useAsyncLoader(async isCurrent => {
        if (!settings.value) {
            const loaded = await getFinanceSettings()
            if (!isCurrent()) return
            settings.value = loaded
            year.value = loaded.currentYear
        }
        await load(year.value, isCurrent)
    })

    watch(year, (now, before) => {
        if (before !== 0) void reload()
    })

    return {settings, year, startMonth, yearLabel, previousLabel, loading, failure, reload}
}
