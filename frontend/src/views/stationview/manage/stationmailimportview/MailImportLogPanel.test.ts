/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AxiosError, AxiosHeaders} from 'axios'
import {MailImportOutcome, MailLogTarget, type LogEntryResponse} from '@/api/generated/schema'
import MailImportLogPanel from './MailImportLogPanel.vue'

const log = vi.hoisted(() => vi.fn())
vi.mock('@/api', () => ({mailImport: {log}}))

function entry(overrides: Partial<LogEntryResponse>): LogEntryResponse {
    return {
        id: 1, mailboxId: 2, ruleId: 3, ruleName: 'Regel', sender: 'post@musterstadt.de', subject: 'Betreff',
        attachmentName: 'scan.pdf', outcome: MailImportOutcome.IMPORTED, reason: null, documentId: null, invoiceId: null,
        target: MailLogTarget.DOCUMENTS, pruned: false, createdAt: '2026-12-01T08:00:00Z', ...overrides,
    }
}

/** The import log: an invoice leads to the invoice, and a reader without the right gets a sentence. */
describe('MailImportLogPanel', () => {
    beforeEach(() => {
        log.mockReset()
    })

    it('links an attachment that became an invoice to the invoice, and a document entry to none', async () => {
        log.mockResolvedValue({
            entries: [
                entry({id: 1, invoiceId: 42, target: MailLogTarget.FINANCE_INBOX, attachmentName: 'rechnung.pdf'}),
                entry({id: 2, documentId: 9}),
                entry({id: 3, outcome: MailImportOutcome.MODULE_OFF, target: MailLogTarget.FINANCE_INBOX}),
            ],
            total: 3,
        })
        const view = await mountSuspended(MailImportLogPanel)
        await flushPromises()

        expect(view.get('[data-testid="log-invoice-1"]').attributes('href')).toBe('/station/finance/invoices/42')
        expect(view.find('[data-testid="log-invoice-2"]').exists()).toBe(false)
        expect(view.text()).toContain('Bereich abgeschaltet')
        expect(view.text()).toContain('Rechnungseingang')
    })

    it('shows a sentence rather than a failure to a reader the log is not open to', async () => {
        log.mockRejectedValue(new AxiosError('forbidden', 'ERR_BAD_REQUEST', undefined, undefined, {
            status: 403, statusText: 'Forbidden', data: {code: 'G-025'}, headers: {}, config: {headers: new AxiosHeaders()},
        }))
        const view = await mountSuspended(MailImportLogPanel)
        await flushPromises()

        expect(view.find('[data-testid="log-not-yours"]').exists()).toBe(true)
    })
})
