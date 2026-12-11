/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {Editor} from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import {createMarkdownTurndown} from './markdownTurndown'
import {PlaceholderChip, labelledText, placeholderContent, placeholderTokens} from './placeholderChip'

const labels = new Map([
    ['member.firstName', 'Vorname'],
    ['pronoun.subject', 'er / sie / Name'],
])

describe('placeholder chips', () => {
    it('turn every stored token into a chip with its label', () => {
        const html = placeholderTokens(labels).prepare('Hallo {{member.firstName}}, {{ pronoun.subject }} kommt.')

        expect(html).toBe('Hallo <span class="placeholder-chip" data-placeholder="member.firstName">Vorname</span>, '
            + '<span class="placeholder-chip" data-placeholder="pronoun.subject">er / sie / Name</span> kommt.')
    })

    it('show a key without a label as the key itself, escaped', () => {
        expect(placeholderTokens(new Map([['a.b', '<b>']])).prepare('{{a.b}} {{x.y}}'))
            .toBe('<span class="placeholder-chip" data-placeholder="a.b">&lt;b&gt;</span> '
                + '<span class="placeholder-chip" data-placeholder="x.y">x.y</span>')
    })

    it('are written back as the token they stand for', () => {
        const turndown = createMarkdownTurndown()
        placeholderTokens(labels).extendTurndown(turndown)

        const markdown = turndown.turndown('<p>Hallo <span data-placeholder="member.firstName" class="placeholder-chip">Vorname</span>!</p>')

        expect(markdown).toBe('Hallo {{member.firstName}}!')
    })

    it('keep the format of a date through the editor and back, without the spaces around it', () => {
        const dated = new Map([['member.birthDate|T. MMMM JJJJ', 'Geburtsdatum (3. Oktober 2026)']])
        const tokens = placeholderTokens(dated)
        const turndown = createMarkdownTurndown()
        tokens.extendTurndown(turndown)

        const html = tokens.prepare('Am {{ member.birthDate | T. MMMM JJJJ }} und {{today|long}}.')

        expect(html).toBe('Am <span class="placeholder-chip" data-placeholder="member.birthDate|T. MMMM JJJJ">'
            + 'Geburtsdatum (3. Oktober 2026)</span> und '
            + '<span class="placeholder-chip" data-placeholder="today|long">today|long</span>.')
        expect(turndown.turndown(`<p>${html}</p>`)).toBe('Am {{member.birthDate|T. MMMM JJJJ}} und {{today|long}}.')
        expect(labelledText('{{member.birthDate|T. MMMM JJJJ}}', dated)).toBe('Geburtsdatum (3. Oktober 2026)')
    })

    it('leave a format the server could never read as text', () => {
        expect(placeholderTokens(labels).prepare('{{member.firstName|"x}}')).toBe('{{member.firstName|"x}}')
    })

    it('are inserted with their key and label', () => {
        expect(placeholderContent('member.firstName', 'Vorname'))
            .toEqual({type: 'placeholderChip', attrs: {key: 'member.firstName', label: 'Vorname'}})
    })

    it('read as their labels in a plain text, a key without one as itself', () => {
        expect(labelledText('{{member.firstName}}, {{ x.y }}', labels)).toBe('Vorname, x.y')
    })

    it('turn a function into one chip and write it back as written, its separator escaped', () => {
        const named = new Map([[String.raw`join(" \"", a.b, c.d)`, 'verbunden']])
        const tokens = placeholderTokens(named)
        const turndown = createMarkdownTurndown()
        tokens.extendTurndown(turndown)

        const html = tokens.prepare(String.raw`Mit {{ join(" \"" , a.b,c.d) }} und {{coalesce(a_b, c)}}.`)

        expect(html).toBe('Mit <span class="placeholder-chip" data-placeholder="join(&quot; \\&quot;&quot;, a.b, c.d)">verbunden</span> und '
            + '<span class="placeholder-chip" data-placeholder="coalesce(a_b, c)">coalesce(a_b, c)</span>.')
        expect(turndown.turndown(`<p>${html}</p>`)).toBe(String.raw`Mit {{join(" \"", a.b, c.d)}} und {{coalesce(a_b, c)}}.`)
    })

    it('show how they are written when hovered, which is not read back', () => {
        const tokens = placeholderTokens(labels)
        const editor = new Editor({extensions: [StarterKit, PlaceholderChip], content: tokens.prepare('Hallo {{member.firstName}}!')})
        const turndown = createMarkdownTurndown()
        tokens.extendTurndown(turndown)

        const html = editor.getHTML()

        expect(html).toContain('title="{{member.firstName}}"')
        expect(turndown.turndown(html)).toBe('Hallo {{member.firstName}}!')
        editor.destroy()
    })

    it('report a click where chips are opened, and take the placeholder that replaces them with its label', () => {
        const clicked: string[] = []
        const conditional = new Map([['if(a, "b")', 'wenn mit: A']])
        const tokens = placeholderTokens(conditional, (token, replace) => {
            clicked.push(token)
            replace('if(a, "c")')
        })
        const editor = new Editor({
            extensions: [StarterKit, ...tokens.extensions],
            content: tokens.prepare('Vor {{if(a, "b")}} nach'),
        })
        let chipAt = -1
        editor.state.doc.descendants((node, position) => {
            if (node.type.name === PlaceholderChip.name) chipAt = position
        })
        const chip = editor.state.doc.nodeAt(chipAt)!

        editor.view.someProp('handleClickOn', handle => handle(editor.view, chipAt, chip, chipAt, new MouseEvent('click'), true))

        expect(clicked).toEqual(['if(a, "b")'])
        expect(editor.state.doc.nodeAt(chipAt)?.attrs.key).toBe('if(a, "c")')
        editor.destroy()
    })
})
