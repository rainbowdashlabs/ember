/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {FinanceCsvPreset, StatementFileFormat, StatementStatus} from '@/api/generated/schema'
import FileUploadField from '@/components/input/FileUploadField.vue'
import StatementUploadDialog from './StatementUploadDialog.vue'

const api = vi.hoisted(() => ({
}))
const push = vi.hoisted(() => vi.fn())

const ledger = vi.hoisted(() => ({
    statementFormat: vi.fn(),
    uploadStatement: vi.fn(),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)
vi.mock('vue-router', async original => ({...await original<typeof import('vue-router')>(), useRouter: () => ({push})}))

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function dialog(): Promise<VueWrapper> {
    view = await mountFinancePage(StatementUploadDialog, {props: {modelValue: true, accountId: 4}})
    return view
}

async function pick(wrapper: VueWrapper, name: string, text: string) {
    wrapper.findComponent(FileUploadField).vm.$emit('select', new File([text], name))
    await flushPromises()
}

/** Reading a statement file: a CAMT.053 file as it is, a CSV file by its bank's layout or by columns picked from its headings. */
describe('StatementUploadDialog', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        ledger.uploadStatement.mockResolvedValue({
            statement: {id: 9, stationId: 's', accountId: 4, fileName: 'a', format: StatementFileFormat.CSV, status: StatementStatus.OPEN,
                knownLines: 0, createdBy: null, createdAt: '2026-03-01T10:00:00Z', completedAt: null},
            lines: [],
        })
    })

    it('reads a CAMT.053 file without asking for a layout and opens its review', async () => {
        ledger.statementFormat.mockResolvedValue({preset: FinanceCsvPreset.SPARKASSE, mapping: null})
        const wrapper = await dialog()

        await pick(wrapper, 'auszug.xml', '<?xml version="1.0"?><Document/>')
        expect(wrapper.find('[data-testid="finance-statement-layout"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-statement-upload-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.uploadStatement).toHaveBeenCalledWith(4, expect.any(File), {preset: null, mapping: null, detect: false})
        expect(push).toHaveBeenCalledWith('/station/finance/statements/9')
    })

    it('detects the layout afresh when automatic is chosen, whatever layout the account keeps', async () => {
        ledger.statementFormat.mockResolvedValue({preset: FinanceCsvPreset.SPARKASSE, mapping: null})
        const wrapper = await dialog()

        await pick(wrapper, 'auszug.csv', 'Datum;Betrag\n01.03.2026;1,00\n')
        await wrapper.get('[data-testid="finance-statement-layout"]').setValue('AUTOMATIC')
        await wrapper.get('[data-testid="finance-statement-upload-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.uploadStatement).toHaveBeenCalledWith(4, expect.any(File), {preset: null, mapping: null, detect: true})
    })

    it('offers the headings of a CSV file as columns and needs the day and the amount', async () => {
        ledger.statementFormat.mockResolvedValue({preset: null, mapping: null})
        const wrapper = await dialog()

        await pick(wrapper, 'auszug.csv', 'Tag;Wert;Text\n01.03.2026;-5,00;Porto\n')
        await wrapper.get('[data-testid="finance-statement-layout"]').setValue('COLUMNS')
        expect(wrapper.get('[data-testid="finance-statement-column-dateColumn"]').text()).toContain('Wert')
        expect(wrapper.get('[data-testid="finance-statement-upload-submit"]').attributes('disabled')).toBeDefined()

        await wrapper.get('[data-testid="finance-statement-column-dateColumn"]').setValue('Tag')
        await wrapper.get('[data-testid="finance-statement-column-amountColumn"]').setValue('Wert')
        await wrapper.get('[data-testid="finance-statement-upload-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.uploadStatement).toHaveBeenCalledWith(4, expect.any(File), {
            preset: null,
            mapping: {dateColumn: 'Tag', amountColumn: 'Wert'},
            detect: false,
        })
    })

    it('starts from the layout kept for the account', async () => {
        ledger.statementFormat.mockResolvedValue({preset: FinanceCsvPreset.ING, mapping: null})
        const wrapper = await dialog()

        await pick(wrapper, 'auszug.csv', 'Buchung;Betrag\n')

        expect((wrapper.get('[data-testid="finance-statement-layout"]').element as HTMLSelectElement).value).toBe('ING')
    })
})
