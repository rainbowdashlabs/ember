/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {AccountAccess, MailRuleTarget, StationModule, type ReadableAccount} from '@/api/generated/schema'

/** The targets in the order the rule form offers them. */
const TARGET_ORDER: readonly MailRuleTarget[] = [MailRuleTarget.DOCUMENTS, MailRuleTarget.FINANCE_INBOX]

/** The module a rule of each target needs to file anything. */
const MODULE_OF: Record<MailRuleTarget, StationModule> = {
    [MailRuleTarget.DOCUMENTS]: StationModule.DOCUMENTS,
    [MailRuleTarget.FINANCE_INBOX]: StationModule.FINANCE,
}

/**
 * The targets a rule can be given: those whose module the station runs, and the rule's own target even when
 * its module is off, so opening a rule never switches it to another target unasked.
 *
 * @param runs    whether the station runs a module
 * @param current the rule's target now, or nothing for a new rule
 */
export function offeredTargets(runs: (module: StationModule) => boolean, current: MailRuleTarget | null): MailRuleTarget[] {
    return TARGET_ORDER.filter(target => target === current || runs(MODULE_OF[target]))
}

/** An account a finance rule can put its invoices on, with its name where the reader can see it. */
export interface RuleAccountChoice {
    id: number
    /** The account's name, or null for the rule's current account when the reader does not read it. */
    name: string | null
}

/**
 * The accounts a finance rule can name: those the reader keeps the books of and that are in use, since only
 * an account's bookkeepers put invoices on it. The rule's current account stays on offer whatever the
 * reader's access, so saving the rule unchanged keeps it.
 *
 * @param readable the accounts the reader reads, with their access
 * @param current  the account the rule names now, or nothing
 */
export function ruleAccountChoices(readable: readonly ReadableAccount[], current: number | null): RuleAccountChoice[] {
    const choices: RuleAccountChoice[] = readable
        .filter(({account, access}) => account.id === current || (access === AccountAccess.BOOKKEEPER && !account.archived))
        .map(({account}) => ({id: account.id, name: account.name}))
    if (current !== null && !choices.some(choice => choice.id === current)) choices.unshift({id: current, name: null})
    return choices
}
