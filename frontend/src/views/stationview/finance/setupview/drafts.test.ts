/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {AccountKind} from '@/api/generated/schema'
import {createAccountSetup, createAudience, createFinanceAccount, createFinanceHolder} from '@/test/mocks/factories'
import {emptyRestriction} from '@/components/input/restriction'
import {accountDraft, accountRequest, namesNobody} from './accountDraft'
import {holderDraft, holderRequest} from './holderDraft'

describe('holderRequest', () => {
    it('trims every field and sends one left empty as not given', () => {
        const draft = {...holderDraft(), name: '  Förderverein  ', taxNumber: ' ', exemptionNoticeDate: '2025-03-14', signatory: ' Sabine '}

        expect(holderRequest(draft)).toEqual({
            name: 'Förderverein', address: null, taxNumber: null, taxOffice: null, exemptionNoticeDate: '2025-03-14',
            exemptPurposes: null, signatory: 'Sabine', vatNote: null, receiptTemplateId: null,
        })
    })

    it('sends a receipt template only where another one than the current one was picked', () => {
        const holder = createFinanceHolder({receiptTemplateId: 5})

        expect(holderRequest(holderDraft(holder), holder).receiptTemplateId).toBeNull()
        expect(holderRequest({...holderDraft(holder), receiptTemplateId: 6}, holder).receiptTemplateId).toBe(6)
        expect(holderRequest({...holderDraft(), receiptTemplateId: 6}).receiptTemplateId).toBe(6)
    })

    it('opens with what a holder already carries', () => {
        const holder = createFinanceHolder({name: 'Jugendfeuerwehr', taxOffice: 'Finanzamt Musterstadt'})

        expect(holderDraft(holder)).toMatchObject({name: 'Jugendfeuerwehr', taxOffice: 'Finanzamt Musterstadt', taxNumber: ''})
    })
})

describe('accountDraft', () => {
    it('picks the only holder there is for a new account', () => {
        const holder = createFinanceHolder()

        expect(accountDraft(null, [holder]).holderId).toBe(holder.id)
        expect(accountDraft(null, [holder, createFinanceHolder()]).holderId).toBeNull()
    })

    it('opens an account with its bank details and its people', () => {
        const setup = createAccountSetup({
            account: createFinanceAccount({kind: AccountKind.BANK, iban: 'DE89370400440532013000', holderId: 4}),
            bookkeepers: createAudience({memberIds: [7]}),
        })

        expect(accountDraft(setup, [])).toMatchObject({holderId: 4, iban: 'DE89370400440532013000', bic: '', bookkeepers: {memberIds: [7]}})
    })
})

describe('accountRequest', () => {
    const base = {...accountDraft(null, []), holderId: 1, name: ' Girokonto ', iban: 'de89 3704 0044 0532 0130 00', bic: 'cobadeffxxx', bankName: ' Sparkasse '}

    it('sends a bank account with its IBAN and BIC compact and in upper case', () => {
        expect(accountRequest(base)).toMatchObject({
            holderId: 1, name: 'Girokonto', kind: AccountKind.BANK, iban: 'DE89370400440532013000', bic: 'COBADEFFXXX', bankName: 'Sparkasse',
        })
    })

    it('leaves the bank details out of a cash box, whatever was typed before the kind changed', () => {
        expect(accountRequest({...base, kind: AccountKind.CASH})).toMatchObject({iban: null, bic: null, bankName: null})
    })
})

describe('namesNobody', () => {
    it('holds only while neither bookkeepers nor viewers name anybody', () => {
        expect(namesNobody({bookkeepers: emptyRestriction(), viewers: emptyRestriction()})).toBe(true)
        expect(namesNobody({bookkeepers: emptyRestriction(), viewers: {...emptyRestriction(), tagIds: [2]}})).toBe(false)
        expect(namesNobody({bookkeepers: {...emptyRestriction(), memberIds: [3]}, viewers: emptyRestriction()})).toBe(false)
    })
})
