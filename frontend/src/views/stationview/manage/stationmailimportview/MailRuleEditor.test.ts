/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {
    AccountAccess,
    CategoryDirection,
    InvoiceDirection,
    MailRuleAction,
    MailRuleTarget,
    MailTitleSource,
    type RuleResponse,
} from '@/api/generated/schema'
import {E_INVOICE_TYPE, type MailRuleDraft} from '@/api/mailImport'
import {createFinanceAccount, createFinanceCategory} from '@/test/mocks/factories'
import MailRuleEditor from './MailRuleEditor.vue'
import RuleFilterFields from './RuleFilterFields.vue'

const api = vi.hoisted(() => ({
    listReadableAccounts: vi.fn(),
    listCategories: vi.fn(),
}))

vi.mock('@/api/finance', () => api)

const KASSE = createFinanceAccount({id: 5, name: 'Kasse'})
const GIRO = createFinanceAccount({id: 6, name: 'Giro'})
const GEAR = createFinanceCategory({id: 7, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
const DUES = createFinanceCategory({id: 8, name: 'Beiträge', direction: CategoryDirection.INCOME})

const FINANCE_RULE = {
    id: 1, mailboxId: 2, name: 'Rechnungen', position: 0, enabled: true, subjectFilter: null, attachmentNameFilter: null,
    acceptedTypes: ['application/pdf'], minSizeBytes: 0, includeInline: false, titleSource: MailTitleSource.SUBJECT,
    hidden: false, keepOnArchive: false, readSubjectForMember: false, action: MailRuleAction.MARK_SEEN, moveToFolder: null,
    senderPatterns: ['rechnung@lieferant.de'], tags: [], target: MailRuleTarget.FINANCE_INBOX,
    financeDirection: InvoiceDirection.INCOMING, financeAccountId: 5, financeCategoryId: 7,
} satisfies RuleResponse

function editor(rule: RuleResponse | null, targets = [MailRuleTarget.DOCUMENTS, MailRuleTarget.FINANCE_INBOX]) {
    return mountSuspended(MailRuleEditor, {props: {rule, supportedTypes: ['application/pdf'], position: 3, targets}})
}

/** The rule form: the fields of each target, and the request it saves. */
describe('MailRuleEditor', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listReadableAccounts.mockResolvedValue([
            {account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null},
            {account: GIRO, access: AccountAccess.VIEWER, fundId: null},
        ])
        api.listCategories.mockResolvedValue([GEAR, DUES])
    })

    it('shows the document fields for a document rule and none of the finance ones', async () => {
        const view = await editor(null)
        await flushPromises()

        expect(view.find('[data-testid="rule-hidden"]').exists()).toBe(true)
        expect(view.find('[data-testid="rule-read-subject"]').exists()).toBe(true)
        expect(view.find('[data-testid="rule-finance-direction"]').exists()).toBe(false)
    })

    it('swaps the document fields for direction, account and category on a finance rule', async () => {
        const view = await editor(null)
        await flushPromises()

        await view.get('[data-testid="rule-target"]').setValue(MailRuleTarget.FINANCE_INBOX)

        expect(view.find('[data-testid="rule-hidden"]').exists()).toBe(false)
        expect(view.find('[data-testid="rule-keep"]').exists()).toBe(false)
        expect(view.find('[data-testid="rule-read-subject"]').exists()).toBe(false)
        expect(view.find('[data-testid="rule-include-inline"]').exists()).toBe(true)
        const accounts = view.findAll('[data-testid="rule-finance-account"] option').map(option => option.text())
        expect(accounts).toContain('Kasse')
        expect(accounts).not.toContain('Giro')
        const categories = view.findAll('[data-testid="rule-finance-category"] option').map(option => option.text())
        expect(categories).toContain('Ausrüstung')
        expect(categories).not.toContain('Beiträge')
    })

    it('keeps the current account and category on offer under a placeholder where the reader cannot see them', async () => {
        api.listReadableAccounts.mockResolvedValue([])
        api.listCategories.mockResolvedValue([])
        const view = await editor({...FINANCE_RULE, financeAccountId: 40, financeCategoryId: 41})
        await flushPromises()

        expect(view.findAll('[data-testid="rule-finance-account"] option').map(option => option.text())).toContain('Bisheriges Konto')
        expect(view.findAll('[data-testid="rule-finance-category"] option').map(option => option.text())).toContain('Bisherige Kategorie')
        await view.get('[data-testid="rule-save"]').trigger('click')
        expect((view.emitted('save')![0] as [MailRuleDraft])[0]).toMatchObject({financeAccountId: 40, financeCategoryId: 41})
    })

    it('offers e-invoices as XML to a finance rule only, and drops them when the rule files into the documents', async () => {
        const fresh = await editor(null)
        await flushPromises()
        expect(fresh.findComponent(RuleFilterFields).props('supportedTypes')).not.toContain(E_INVOICE_TYPE)

        const view = await editor(FINANCE_RULE)
        await flushPromises()
        expect(view.findComponent(RuleFilterFields).props('supportedTypes')).toContain(E_INVOICE_TYPE)
        view.findComponent(RuleFilterFields).vm.$emit('update:acceptedTypes', ['application/pdf', E_INVOICE_TYPE])
        await view.get('[data-testid="rule-target"]').setValue(MailRuleTarget.DOCUMENTS)
        await view.get('[data-testid="rule-save"]').trigger('click')

        expect((view.emitted('save')![0] as [MailRuleDraft])[0].acceptedTypes).toEqual(['application/pdf'])
    })

    it('offers only the targets it is given', async () => {
        const view = await editor(null, [MailRuleTarget.FINANCE_INBOX])
        await flushPromises()

        expect(view.findAll('[data-testid="rule-target"] option').map(option => option.attributes('value')))
            .toEqual([MailRuleTarget.FINANCE_INBOX])
        expect(view.find('[data-testid="rule-finance-direction"]').exists()).toBe(true)
    })

    it('saves a finance rule with its defaults and without what only documents have', async () => {
        const view = await editor(FINANCE_RULE)
        await flushPromises()

        await view.get('[data-testid="rule-save"]').trigger('click')

        const [request] = view.emitted('save')![0] as [MailRuleDraft]
        expect(request).toMatchObject({
            target: MailRuleTarget.FINANCE_INBOX,
            financeDirection: InvoiceDirection.INCOMING,
            financeAccountId: 5,
            financeCategoryId: 7,
            hidden: false,
            readSubjectForMember: false,
            tags: [],
        })
    })

    it('drops the category when the direction no longer fits it, and saves a document rule without finance fields', async () => {
        const view = await editor(FINANCE_RULE)
        await flushPromises()

        await view.get('[data-testid="rule-finance-direction"]').setValue(InvoiceDirection.OUTGOING)
        await view.get('[data-testid="rule-save"]').trigger('click')
        expect((view.emitted('save')![0] as [MailRuleDraft])[0]).toMatchObject({financeDirection: InvoiceDirection.OUTGOING, financeCategoryId: null})

        await view.get('[data-testid="rule-target"]').setValue(MailRuleTarget.DOCUMENTS)
        await view.get('[data-testid="rule-save"]').trigger('click')
        expect((view.emitted('save')![1] as [MailRuleDraft])[0]).toMatchObject({
            target: MailRuleTarget.DOCUMENTS, financeDirection: null, financeAccountId: null, financeCategoryId: null,
        })
    })
})
