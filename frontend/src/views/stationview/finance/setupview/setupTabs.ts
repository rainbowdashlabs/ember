/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * The tabs of the finance setup, in the order the page shows them.
 *
 * @param t the translation function
 */
export function setupTabs(t: (key: string) => string): {key: string, label: string}[] {
    return [
        {key: 'accounts', label: t('finance.setup.tabAccounts')},
        {key: 'holders', label: t('finance.setup.tabHolders')},
        {key: 'categories', label: t('finance.setup.tabCategories')},
        {key: 'budget', label: t('finance.setup.tabBudget')},
        {key: 'partners', label: t('finance.setup.tabPartners')},
    ]
}
