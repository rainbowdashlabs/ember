/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, shallowRef, toValue, type MaybeRefOrGetter} from 'vue'
import {StationModule, StationPermission, type ReadableAccount} from '@/api/generated/schema'
import {listMyFunds} from '@/api/finance'
import {listReachedPartnerAccounts} from '@/api/financeFederation'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {bookableAccounts, bookablePartners, NO_REACH, wholeBookkeeping, type FinanceReachView} from '@/components/finance/reach'
import {usePermissions} from '@/composables/usePermissions'

/** What a view asks of the reach beyond the accounts and funds. */
export interface FinanceReachOptions {
    /** Whether the accounts of partner stations the reader reaches are loaded too, where dues may be collected. */
    partners?: boolean
}

/** How one load of the reach treats failures and the funds. */
export interface FinanceReachLoad {
    /** Whether a failing account or fund list fails the load, instead of counting as nothing. */
    required?: boolean
    /** Whether the funds are read only for a reader who keeps the books of no whole account. */
    fundsUnlessWhole?: boolean
}

/**
 * What the reader reaches of the finances a view shows, loaded once per view: the accounts and funds they read or
 * keep the books of, and the partners' accounts where the view asks for them. A partner's shared account reaches
 * that account alone and none of the reader's own funds. Whatever cannot be read counts as nothing, unless a load requires it.
 *
 * The reach carries whether the reader sets up the station's finances, which never holds on a partner's account,
 * and offers the accounts the reader books on.
 *
 * @param source  where the finances come from, the station's own where left out
 * @param options what is loaded beyond the accounts and funds
 */
export function useFinanceReach(source: MaybeRefOrGetter<FinanceSource> = localFinanceSource(), options: FinanceReachOptions = {}) {
    const {hasPermission, isModuleEnabled} = usePermissions()
    const loaded = shallowRef<FinanceReachView>(NO_REACH)
    const managesFinances = computed(() => toValue(source).partner === null
        && isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
    const reach = computed<FinanceReachView>(() => ({...loaded.value, managesFinances: managesFinances.value}))
    const bookkeeping = computed(() => bookableAccounts(reach.value))
    const keepsWhole = computed(() => wholeBookkeeping(reach.value).length > 0)
    const bookablePartnerAccounts = computed(() => bookablePartners(reach.value))

    /**
     * Loads the reach afresh and returns it.
     *
     * @param how whether failures fail the load, and whether the funds of a keeper of a whole account are skipped
     */
    async function load(how: FinanceReachLoad = {}): Promise<FinanceReachView> {
        const from = toValue(source)
        const read = <T>(list: Promise<T[]>): Promise<T[]> => how.required ? list : list.catch(() => [])
        const readFunds = (accounts: readonly ReadableAccount[]) => from.partner
            || (how.fundsUnlessWhole && wholeBookkeeping({accounts, funds: []}).length > 0)
            ? Promise.resolve([])
            : read(listMyFunds())
        const accountsLoad = read(from.accounts())
        const [accounts, funds, partners] = await Promise.all([
            accountsLoad,
            how.fundsUnlessWhole ? accountsLoad.then(readFunds) : readFunds([]),
            options.partners && !from.partner ? listReachedPartnerAccounts().catch(() => []) : Promise.resolve([]),
        ])
        loaded.value = {accounts, funds, partners}
        return reach.value
    }

    return {reach, managesFinances, bookkeeping, keepsWhole, bookablePartnerAccounts, load}
}
