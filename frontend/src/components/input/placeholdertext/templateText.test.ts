/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {templateTextDoc, templateTextOf} from './templateText'

const known = new Map([
    ['member.firstName', 'Vorname'],
    ['member.phone', 'Telefon'],
    ['member.mobile', 'Mobil'],
    ['coalesce(member.phone, member.mobile)', 'erstes von: Telefon, Mobil'],
    ['coalesce(member.phone, member.fax)', 'erstes von: Telefon, member.fax'],
])
const labels = {labels: known, loaded: true}

/** A template text as the document of its input, and back. */
describe('template text documents', () => {
    it('show text, a key and a function as chips with their labels and an unknown one as how it is written', () => {
        const doc = templateTextDoc('Hallo {{ member.firstName }}, {{coalesce(member.phone,member.mobile)}} {{x.y}}', labels, false)

        expect(doc.content).toHaveLength(1)
        expect(doc.content![0]!.content).toEqual([
            {type: 'text', text: 'Hallo '},
            {type: 'placeholderChip', attrs: {key: 'member.firstName', label: 'Vorname', raw: '{{ member.firstName }}', unknown: false}},
            {type: 'text', text: ', '},
            {type: 'placeholderChip', attrs: {
                key: 'coalesce(member.phone, member.mobile)', label: 'erstes von: Telefon, Mobil',
                raw: '{{coalesce(member.phone,member.mobile)}}', unknown: false,
            }},
            {type: 'text', text: ' '},
            {type: 'placeholderChip', attrs: {key: 'x.y', label: 'x.y', raw: '{{x.y}}', unknown: true}},
        ])
    })

    it('mark a function with a key the catalogue lacks, and nothing while the catalogue is not read', () => {
        const [chip] = templateTextDoc('{{coalesce(member.phone, member.fax)}}', labels, false).content![0]!.content!

        expect(chip!.attrs).toMatchObject({label: 'erstes von: Telefon, member.fax', unknown: true})
        expect(templateTextDoc('{{x.y}}', {labels: known, loaded: false}, false).content![0]!.content![0]!.attrs)
            .toMatchObject({label: 'x.y', unknown: false})
    })

    it('keep a function that cannot be read as text', () => {
        expect(templateTextDoc('a {{coalesce(x)}} b', labels, false).content![0]!.content)
            .toEqual([{type: 'text', text: 'a {{coalesce(x)}} b'}])
    })

    it('come back as exactly the text that went in', () => {
        for (const text of ['', 'Nur Text', '{{ member.firstName }}!', String.raw`{{join(" \"", a, b)}}{{coalesce(x)}}`]) {
            expect(templateTextOf(templateTextDoc(text, labels, false))).toBe(text)
        }
        expect(templateTextOf(templateTextDoc('Zeile 1\n\n{{member.firstName}}', labels, true))).toBe('Zeile 1\n\n{{member.firstName}}')
    })

    it('write a chip inserted now as its token in braces', () => {
        expect(templateTextOf({type: 'doc', content: [{type: 'paragraph', content: [
            {type: 'placeholderChip', attrs: {key: 'member.birthDate|long', label: 'Geburtsdatum', raw: null}},
        ]}]})).toBe('{{member.birthDate|long}}')
    })
})
