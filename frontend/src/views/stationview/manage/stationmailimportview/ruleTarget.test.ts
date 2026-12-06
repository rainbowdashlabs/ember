/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment node */
import {describe, expect, it} from 'vitest'
import {AccountAccess, MailRuleTarget, StationModule} from '@/api/generated/schema'
import {createFinanceAccount} from '@/test/mocks/factories'
import {offeredTargets, ruleAccountChoices} from './ruleTarget'

/** Which targets and accounts a rule is offered. */
describe('ruleTarget', () => {
    const only = (...on: StationModule[]) => (module: StationModule) => on.includes(module)

    it('offers the targets whose module runs, and keeps a rule on its own target', () => {
        expect(offeredTargets(only(StationModule.DOCUMENTS, StationModule.FINANCE), null))
            .toEqual([MailRuleTarget.DOCUMENTS, MailRuleTarget.FINANCE_INBOX])
        expect(offeredTargets(only(StationModule.FINANCE), null)).toEqual([MailRuleTarget.FINANCE_INBOX])
        expect(offeredTargets(only(StationModule.FINANCE), MailRuleTarget.DOCUMENTS))
            .toEqual([MailRuleTarget.DOCUMENTS, MailRuleTarget.FINANCE_INBOX])
    })

    it('offers the accounts the reader keeps the books of, and keeps the current one whatever the access', () => {
        const kept = {account: createFinanceAccount({id: 1, name: 'Kasse'}), access: AccountAccess.BOOKKEEPER, fundId: null}
        const read = {account: createFinanceAccount({id: 2, name: 'Giro'}), access: AccountAccess.VIEWER, fundId: null}
        const archived = {account: createFinanceAccount({id: 3, name: 'Alt', archived: true}), access: AccountAccess.BOOKKEEPER, fundId: null}

        expect(ruleAccountChoices([kept, read, archived], null)).toEqual([{id: 1, name: 'Kasse'}])
        expect(ruleAccountChoices([kept, read, archived], 2)).toEqual([{id: 1, name: 'Kasse'}, {id: 2, name: 'Giro'}])
        expect(ruleAccountChoices([kept], 9)).toEqual([{id: 9, name: null}, {id: 1, name: 'Kasse'}])
    })
})
