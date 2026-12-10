/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {PlaceholderCategory, TemplateFinanceKind} from '@/api/generated/schema'
import {CATALOGUE} from './fixtures'
import {
    branchesAlong,
    offeredPlaceholders,
    placeholdersOfTemplate,
    placeholderTree,
    searchPlaceholders,
    type PlaceholderNode,
} from './placeholderTree'

const EVERYTHING = {legal: false}

function names(nodes: PlaceholderNode[]) {
    return nodes.map(node => `${node.kind}:${node.name}`)
}

function keys(placeholders: {key: string}[]) {
    return placeholders.map(placeholder => placeholder.key)
}

describe('the placeholders a place offers', () => {
    it('leaves the called name out of a legal template', () => {
        expect(keys(offeredPlaceholders(CATALOGUE, {...EVERYTHING, legal: true}))).not.toContain('member.calledName')
        expect(keys(offeredPlaceholders(CATALOGUE, EVERYTHING))).toContain('member.calledName')
    })

})

describe('the placeholders a template can name', () => {
    it('leaves the appointment out of a template that is not for appointments', () => {
        expect(keys(placeholdersOfTemplate(CATALOGUE, false))).not.toContain('event.name')
        expect(keys(placeholdersOfTemplate(CATALOGUE, false))).toContain('member.calledName')
    })

    it('offers the appointment to a template for appointments', () => {
        expect(keys(placeholdersOfTemplate(CATALOGUE, true))).toEqual(keys(CATALOGUE))
    })

    it('offers the finance values and no member to a finance template, and no finance value otherwise', () => {
        const finance = {key: 'finance.amount', label: 'Betrag', category: PlaceholderCategory.FINANCE, path: ['Finanzen', 'Betrag'],
            informal: false, eventOnly: false, dateKind: null}
        const withFinance = [...CATALOGUE, finance]

        expect(keys(placeholdersOfTemplate(withFinance, false))).not.toContain('finance.amount')
        const offered = keys(placeholdersOfTemplate(withFinance, false, TemplateFinanceKind.INVOICE))
        expect(offered).toContain('finance.amount')
        expect(offered).not.toContain('member.calledName')
    })

    it('offers the values of a loan to an invoice and a rental agreement only, and no finance value to a rental agreement', () => {
        const finance = {key: 'finance.amount', label: 'Betrag', category: PlaceholderCategory.FINANCE, path: ['Finanzen', 'Betrag'],
            informal: false, eventOnly: false, dateKind: null}
        const loan = {key: 'loan.borrowerName', label: 'Name der ausleihenden Person', category: PlaceholderCategory.LOAN,
            path: ['Ausleihe', 'Name der ausleihenden Person'], informal: false, eventOnly: false, dateKind: null}
        const catalogue = [...CATALOGUE, finance, loan]

        const agreement = keys(placeholdersOfTemplate(catalogue, false, TemplateFinanceKind.RENTAL_AGREEMENT))
        expect(agreement).toContain('loan.borrowerName')
        expect(agreement).not.toContain('finance.amount')
        expect(agreement).not.toContain('member.calledName')
        expect(keys(placeholdersOfTemplate(catalogue, false, TemplateFinanceKind.INVOICE))).toContain('loan.borrowerName')
        expect(keys(placeholdersOfTemplate(catalogue, false, TemplateFinanceKind.DONATION_RECEIPT))).not.toContain('loan.borrowerName')
        expect(keys(placeholdersOfTemplate(catalogue, false))).not.toContain('loan.borrowerName')
    })
})

describe('the path the picker walks', () => {
    const tree = placeholderTree(CATALOGUE)

    it('has one category per category of the catalogue, in its order', () => {
        expect(tree.map(category => category.category)).toEqual([
            PlaceholderCategory.MEMBER,
            PlaceholderCategory.PRONOUNS,
            PlaceholderCategory.GUARDIAN1,
            PlaceholderCategory.APPOINTMENT,
        ])
        expect(tree[0]?.name).toBe('Mitglied')
    })

    it('splits the member into the details and the profile, and the profile by its headings', () => {
        expect(names(tree[0]?.children ?? [])).toEqual(['branch:Stammdaten', 'branch:Profil'])
        const profile = branchesAlong(tree, ['Mitglied', 'Profil']).at(-1)
        expect(names(profile?.children ?? [])).toEqual(['leaf:Schule', 'branch:Medizinisches'])
        const medical = branchesAlong(tree, ['Mitglied', 'Profil', 'Medizinisches']).at(-1)
        expect(medical?.children).toEqual([{kind: 'leaf', name: 'Allergien', placeholder: CATALOGUE[3]}])
    })

    it('leads a possessive through its role and its place in the sentence', () => {
        const steps = ['Pronomen', 'Wessen (sein / ihr)', 'Am Satzanfang']
        const place = branchesAlong(tree, steps)

        expect(place.map(branch => branch.name)).toEqual(steps)
        expect(names(place[2]?.children ?? [])).toEqual(['leaf:Seine / Ihre / Vornamens'])
    })

    it('follows a trail only as far as it is still there', () => {
        expect(branchesAlong(tree, ['Mitglied', 'Weg', 'Profil']).map(branch => branch.name)).toEqual(['Mitglied'])
        expect(branchesAlong(tree, ['Nirgends'])).toEqual([])
        expect(branchesAlong(tree, [])).toEqual([])
    })
})

describe('the search of the picker', () => {
    it('finds by label, path and key, whatever the case, every word anywhere', () => {
        expect(keys(searchPlaceholders(CATALOGUE, 'allergien'))).toEqual(['profile.2', 'guardian1.profile.2'])
        expect(keys(searchPlaceholders(CATALOGUE, 'erziehungsberechtigte allergien'))).toEqual(['guardian1.profile.2'])
        expect(keys(searchPlaceholders(CATALOGUE, 'pronoun.subject'))).toEqual(['pronoun.subject'])
        expect(keys(searchPlaceholders(CATALOGUE, 'Satzanfang'))).toEqual(['pronoun.possessive.start.e'])
    })

    it('finds nothing for an empty search', () => {
        expect(searchPlaceholders(CATALOGUE, '   ')).toEqual([])
    })
})
