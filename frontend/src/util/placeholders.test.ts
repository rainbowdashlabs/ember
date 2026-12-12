/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {
    placeholderOfToken,
    placeholderToken,
    replaceTemplatePlaceholders,
    formulaKeys,
    templateKeys,
    templatePlaceholders,
    templateTextSegments,
} from './placeholders'

function expressionsOf(text: string) {
    return templatePlaceholders(text).map(found => found.expression)
}

/** Placeholders and functions of placeholders, read as the server reads them. */
describe('template placeholders', () => {
    it('read keys and formats, and a function as a formula spelled as written', () => {
        expect(expressionsOf('{{ member.firstName }} {{member.birthDate| long }}')).toEqual([
            {kind: 'key', written: 'member.firstName'},
            {kind: 'key', written: 'member.birthDate|long'},
        ])
        expect(expressionsOf('{{ coalesce( member.calledName ,member.firstName ) }}')).toEqual([
            {kind: 'formula', name: 'coalesce', source: 'member.calledName ,member.firstName', keys: ['member.calledName', 'member.firstName']},
        ])
        expect(expressionsOf('{{join(", ", station.address, member.birthDate|long, today|TT.MM.JJJJ)}}')).toEqual([{
            kind: 'formula',
            name: 'join',
            source: '", ", station.address, member.birthDate|long, today|TT.MM.JJJJ',
            keys: ['station.address', 'member.birthDate|long', 'today|TT.MM.JJJJ'],
        }])
        expect(expressionsOf('{{concat("Herr ", member.lastName)}} {{age(member.birthDate)}}').map(found => found.kind))
            .toEqual(['formula', 'formula'])
    })

    it('spell a function as written, its quotes and backslashes kept, and read the spelling back', () => {
        const [join] = expressionsOf(String.raw`{{join(" \"\\ ", a,b)}}`)

        expect(placeholderToken(join!)).toBe(String.raw`join(" \"\\ ", a,b)`)
        expect(placeholderOfToken(placeholderToken(join!))).toEqual(join)
    })

    it('take a function written wrongly as malformed, up to the next closing braces', () => {
        for (const text of ['{{join(" ")}}', '{{Coalesce(a, b)}}', '{{first(a, b)}}', '{{join(" , a, b)}}',
            '{{empty(a, b)}}', '{{age(a, b, c)}}', '{{coalesce(a, b) x}}']) {
            const [found, ...rest] = templatePlaceholders(`x ${text} y`)
            expect(rest).toEqual([])
            expect(found?.expression).toEqual({kind: 'malformed', raw: text})
        }
    })

    it('leave text between braces that is neither a key nor a function as text', () => {
        expect(expressionsOf('{{ zwei Wörter }} {{a|"b}}')).toEqual([])
    })

    it('collect the keys of functions with those of keys, each once', () => {
        expect(templateKeys('{{a}} {{coalesce(b, a)}} {{join("-", c, b)}}')).toEqual(['a', 'b', 'c'])
    })

    it('replace keys and functions by their token, leaving a malformed one standing', () => {
        expect(replaceTemplatePlaceholders('{{ a }}/{{coalesce(b,c)}}/{{first(b)}}', token => `[${token}]`))
            .toBe('[a]/[coalesce(b,c)]/{{first(b)}}')
    })

    it('cut a text into text and placeholders that put together are the text again', () => {
        const text = 'Hallo {{ a }}{{coalesce(b,c)}} und {{first(b)}} {{zwei Wörter}}'

        expect(templateTextSegments(text)).toEqual([
            {kind: 'text', text: 'Hallo '},
            {kind: 'placeholder', token: 'a', raw: '{{ a }}'},
            {kind: 'placeholder', token: 'coalesce(b,c)', raw: '{{coalesce(b,c)}}'},
            {kind: 'text', text: ' und {{first(b)}} {{zwei Wörter}}'},
        ])
        expect(templateTextSegments(text).map(segment => segment.kind === 'text' ? segment.text : segment.raw).join('')).toBe(text)
        expect(templateTextSegments('')).toEqual([])
    })
})

/** The keys of a formula, read the way the server reads a condition. */
describe('formula keys', () => {
    it('reads bare keys with their formats and leaves out texts, functions and truth values', () => {
        expect(formulaKeys('profile.16 != "weiblich" && !empty(member.email|short) || ask.x == "a \\" profile.9"'))
            .toEqual(['profile.16', 'member.email|short', 'ask.x'])
        expect(formulaKeys('coalesce(guardian1.fullName, member.firstName) == "Max" && true || q.3||FALSE'))
            .toEqual(['guardian1.fullName', 'member.firstName', 'q.3'])
        expect(formulaKeys('')).toEqual([])
    })
})

/** Functions of formulas, read with the same spelling the server looks them up by. */
describe('formula functions', () => {
    it('reads an if whole, with the keys of all its parts and its spelling as the server has it', () => {
        const text = 'A {{ if( profile.16 == "w, x)", concat("Frau ", member.lastName), "Hallo" ) }} B'
        const [found] = templatePlaceholders(text)

        expect(found?.expression).toEqual({
            kind: 'formula',
            name: 'if',
            source: 'profile.16 == "w, x)", concat("Frau ", member.lastName), "Hallo"',
            keys: ['profile.16', 'member.lastName'],
        })
        expect(placeholderToken(found!.expression)).toBe('if(profile.16 == "w, x)", concat("Frau ", member.lastName), "Hallo")')
        expect(text.slice(found!.end)).toBe(' B')
        expect(templateKeys(text)).toEqual(['profile.16', 'member.lastName'])
    })

    it('reads a check as written and an if of too few or too many parts as malformed', () => {
        expect(expressionsOf('{{check( a == 1 )}}')).toEqual([{kind: 'formula', name: 'check', source: ' a == 1 ', keys: ['a']}])
        expect(expressionsOf('{{if(a)}}')[0]?.kind).toBe('malformed')
        expect(expressionsOf('{{if(a, b, c, d)}}')[0]?.kind).toBe('malformed')
        expect(expressionsOf('{{if(a, "b)}}')[0]?.kind).toBe('malformed')
    })
})
