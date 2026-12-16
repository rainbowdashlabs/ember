/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {emptyRecipient, recipientChosen, recipientRequest} from './financeDocuments'

/** The recipient of an invoice or a receipt as the dialogs send it. */
describe('financeDocuments', () => {
    it('sends only the kind of recipient chosen and leaves empty addresses to the server', () => {
        const draft = {...emptyRecipient(), payeeKind: 'COUNTERPARTY' as const, counterpartyId: 4, memberId: 7, address: ' ', email: ' a@b.de '}

        expect(recipientRequest(draft)).toEqual({memberId: null, counterpartyId: 4, name: null, address: null, email: 'a@b.de'})
    })

    it('needs a member, an entry or a typed name', () => {
        expect(recipientChosen(emptyRecipient())).toBe(false)
        expect(recipientChosen({...emptyRecipient(), payeeKind: 'TEXT', payeeName: 'Erika'})).toBe(true)
    })
})
