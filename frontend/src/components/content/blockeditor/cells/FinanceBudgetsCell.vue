/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import * as publicPages from '@/api/publicPages'
import EmptyHint from '@/components/typography/EmptyHint.vue'
import {formatCents} from '@/components/finance/money'
import {budgetUsage, type BudgetUsageKeys} from '@/components/finance/budgets'
import {formatDate, shiftIsoDate} from '@/util/format'
import type {FinanceBudgetsConfig, FinancePublicBudget} from '@/api/generated/schema'

/**
 * The running budgets of a station on its public pages: per budget the category and its name, the
 * amount, its use and the period: what an expense budget used and has left, an overspent one marked as a
 * warning, or what an income budget took in and has open. They are read once the page is in the browser, as the
 * other blocks reading station data do, so the server renders the frame only. A station that does not
 * open its budgets to the public answers no budgets, and the block shows a hint instead.
 */
const props = defineProps<{
    config: FinanceBudgetsConfig
    stationUid?: string
}>()

const {t} = useI18n()
const PUBLIC_USAGE_KEYS: BudgetUsageKeys = {spending: 'stationPages.cells.financeUsage', income: 'stationPages.cells.financeUsageIncome'}

function usageOf(budget: FinancePublicBudget) {
    return budgetUsage(budget.usedCents, budget.leftCents, budget.takesIncome, t, PUBLIC_USAGE_KEYS)
}
const budgets = ref<FinancePublicBudget[]>([])
const loaded = ref(false)

async function resolve() {
    if (!props.stationUid) return
    try {
        budgets.value = await publicPages.listPublicFinanceBudgets(props.stationUid)
    } catch {
        budgets.value = []
    }
    loaded.value = true
}

onMounted(resolve)
watch(() => props.stationUid, resolve)
</script>

<template>
    <div class="space-y-2" data-testid="finance-budgets-cell">
        <p v-if="config.title" class="font-semibold">{{ config.title }}</p>
        <ul v-if="budgets.length > 0" class="grid grid-cols-1 gap-2 sm:grid-cols-2">
            <li v-for="(budget, index) in budgets" :key="index" class="space-y-1 rounded-theme border border-(--border) px-3 py-2"
                data-testid="finance-budgets-cell-budget">
                <div class="flex flex-wrap items-baseline justify-between gap-2">
                    <span class="font-medium">{{ budget.categoryName }}<template v-if="budget.name">, {{ budget.name }}</template></span>
                    <span class="font-mono">{{ formatCents(budget.amountCents) }}</span>
                </div>
                <p class="text-sm" :class="usageOf(budget)?.warning ? 'font-semibold text-error' : 'text-(--text-muted)'"
                   data-testid="finance-budgets-cell-usage">
                    {{ usageOf(budget)?.text }}
                </p>
                <p class="text-xs text-(--text-muted)">
                    {{ t('stationPages.cells.financePeriod', {first: formatDate(budget.periodStart), last: formatDate(shiftIsoDate(budget.periodEnd, -1))}) }}
                </p>
            </li>
        </ul>
        <EmptyHint v-else-if="loaded" data-testid="finance-budgets-cell-empty">{{ t('stationPages.cells.financeNone') }}</EmptyHint>
    </div>
</template>
