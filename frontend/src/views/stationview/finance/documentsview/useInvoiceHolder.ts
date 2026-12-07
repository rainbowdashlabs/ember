/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onMounted, ref, watch, type Ref} from 'vue'
import type {FinanceAccount, FinanceFund, FinanceInvoiceHolder} from '@/api/generated/schema'
import {listFunds, listInvoiceHolders} from '@/api/finance'

/**
 * The holder an invoice being written is issued by, with whether it is liable to VAT: the holder of the chosen fund,
 * or of the account where no fund is chosen. The holders come from the ones whose books the reader keeps; a holder
 * not among them, or none chosen yet, counts as not liable, so no VAT is offered that the server would refuse.
 *
 * @param accounts  the accounts the reader keeps the books of
 * @param accountId the chosen account
 * @param fundId    the chosen fund, or null for the account's first
 */
export function useInvoiceHolder(
    accounts: () => readonly FinanceAccount[], accountId: Ref<number | null>, fundId: Ref<number | null>) {
    const holders = ref<FinanceInvoiceHolder[]>([])
    const funds = ref<FinanceFund[]>([])

    onMounted(async () => {
        holders.value = await listInvoiceHolders().catch(() => [])
    })

    watch(accountId, async id => {
        const loaded = id === null ? [] : await listFunds(id).catch(() => [])
        if (id === accountId.value) funds.value = loaded
    }, {immediate: true})

    const holder = computed(() => {
        const fundHolder = funds.value.find(fund => fund.id === fundId.value)?.holderId
        const holderId = fundHolder ?? accounts().find(account => account.id === accountId.value)?.holderId
        return holders.value.find(candidate => candidate.id === holderId) ?? null
    })
    const vatLiable = computed(() => holder.value?.vatLiable ?? false)

    return {holder, vatLiable}
}
