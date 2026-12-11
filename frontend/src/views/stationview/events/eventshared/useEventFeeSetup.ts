/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, watch} from 'vue'
import type {EventBudget, FinanceCategory, FinanceFund} from '@/api/generated/schema'
import {getEventBudget, listCategories, listFunds, type EventBudgetOwner} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {feeDefaultsOf} from '@/components/finance/eventBudgets'
import {localFinanceSource} from '@/components/finance/financeSource'
import {booksOn} from '@/components/finance/reach'
import {useFinanceReach} from '@/composables/useFinanceReach'

/**
 * What asking a fee on an appointment or event group needs: the accounts and partner accounts the reader keeps the
 * books of, whether they may ask one at all, the categories and groups the dialog offers, and where a new fee starts,
 * which is the account, fund and category of the budget the appointment or group spends.
 *
 * @param owner     the appointment or event group whose budget a new fee starts from, nothing while it is not saved
 * @param canAsk    whether the reader edits the appointment or group, without which no fee is asked
 * @param budgetGiven the budget as the page already loaded it; left out, it is loaded here
 */
export function useEventFeeSetup(
    owner: () => EventBudgetOwner | null,
    canAsk: () => boolean,
    budgetGiven?: () => EventBudget | null | undefined,
) {
    const categories = ref<FinanceCategory[]>([])
    const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
    const loadedBudget = ref<EventBudget | null>(null)
    const keptFunds = ref<FinanceFund[]>([])
    const budget = computed(() => {
        const given = budgetGiven?.()
        return given === undefined ? loadedBudget.value : given
    })

    const {reach, bookkeeping, bookablePartnerAccounts: partners, load: loadReach} = useFinanceReach(localFinanceSource(), {partners: true})
    const mayAsk = computed(() => canAsk() && (bookkeeping.value.length > 0 || partners.value.length > 0))
    const defaults = computed(() => feeDefaultsOf(budget.value, bookkeeping.value, keptFunds.value, categories.value))

    watch([() => budget.value?.budget?.budget.accountId ?? null, reach], async ([accountId]) => {
        keptFunds.value = accountId === null
            ? []
            : (await listFunds(accountId).catch(() => [])).filter(fund => booksOn(reach.value, accountId, fund.id))
    }, {immediate: true})

    /** Loads what the reader reaches, and once they may ask a fee, what the dialog offers. */
    async function load(): Promise<void> {
        await loadReach()
        if (!mayAsk.value || categories.value.length > 0) return
        const target = owner()
        const [loadedCategories, groups, ownBudget] = await Promise.all([
            listCategories().catch(() => []),
            listGroups().catch(() => []),
            target !== null && budgetGiven?.() === undefined ? getEventBudget(target).catch(() => null) : Promise.resolve(null),
        ])
        categories.value = loadedCategories
        choices.value = {groups, tags: [], members: []}
        loadedBudget.value = ownBudget
    }

    return {reach, bookkeeping, partners, mayAsk, categories, choices, defaults, load}
}

/** What asking a fee on an appointment or event group needs, as {@link useEventFeeSetup} hands it out. */
export type EventFeeSetup = ReturnType<typeof useEventFeeSetup>
