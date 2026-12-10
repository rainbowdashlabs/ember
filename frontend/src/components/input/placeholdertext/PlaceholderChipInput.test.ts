/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {EditorContent, type Editor} from '@tiptap/vue-3'
import PlaceholderChipInput from './PlaceholderChipInput.vue'

const labels = new Map([
    ['member.firstName', 'Vorname'],
    ['member.lastName', 'Nachname'],
    ['coalesce(member.firstName, member.shoeSize)', 'erstes von: Vorname, member.shoeSize'],
])

const mounted: VueWrapper[] = []

afterEach(() => {
    mounted.splice(0).forEach(wrapper => wrapper.unmount())
})

async function mountInput(modelValue: string, options: {multiline?: boolean, labelled?: boolean} = {}) {
    const input = await mountSuspended(PlaceholderChipInput, {
        props: {
            modelValue,
            labels: options.labelled === false ? undefined : labels,
            multiline: options.multiline ?? false,
            prompt: 'Leer',
            ariaLabel: 'Titel',
            testId: 'text',
        },
        attachTo: document.body,
    })
    mounted.push(input)
    await flushPromises()
    const editor = input.findComponent(EditorContent).props('editor') as Editor
    return {input, editor}
}

function emitted(input: VueWrapper): string[] {
    return (input.emitted('update:modelValue') ?? []).map(event => event[0] as string)
}

function insert(input: VueWrapper, token: string) {
    (input.vm as unknown as {insert: (token: string) => void}).insert(token)
}

function chips(input: VueWrapper): string[] {
    return input.findAll('.placeholder-chip').map(chip => chip.text())
}

/** A template text with its placeholders as chips, stored as the text with the placeholders in braces. */
describe('PlaceholderChipInput', () => {
    it('shows each placeholder as a chip by its label, a key or a function key the catalogue lacks marked', async () => {
        const {input} = await mountInput('Hallo {{member.firstName}} {{x.y}} {{coalesce(member.firstName, member.shoeSize)}}')
        const shown = input.findAll('.placeholder-chip')

        expect(chips(input)).toEqual(['Vorname', 'x.y', 'erstes von: Vorname, member.shoeSize'])
        expect(shown.map(chip => chip.classes().includes('placeholder-chip--unknown'))).toEqual([false, true, true])
    })

    it('shows how each placeholder is written when it is hovered', async () => {
        const {input} = await mountInput('{{ member.firstName }} {{coalesce(member.lastName,member.firstName)}}')

        expect(input.findAll('.placeholder-chip').map(chip => chip.attributes('title')))
            .toEqual(['{{ member.firstName }}', '{{coalesce(member.lastName,member.firstName)}}'])
    })

    it('marks nothing unknown while no catalogue is read', async () => {
        const {input} = await mountInput('{{member.firstName}}', {labelled: false})

        expect(chips(input)).toEqual(['member.firstName'])
        expect(input.find('.placeholder-chip--unknown').exists()).toBe(false)
    })

    it('is called by its field and shows its prompt to a screen reader', async () => {
        const {input} = await mountInput('')
        const box = input.find('[data-testid="text"]')

        expect(box.attributes('aria-label')).toBe('Titel')
        expect(box.attributes('aria-placeholder')).toBe('Leer')
        expect(box.attributes('role')).toBe('textbox')
    })

    it('sends nothing while nobody changes the text, and reads as the text in plain', async () => {
        const {input, editor} = await mountInput('{{ member.firstName }} und {{coalesce(member.lastName,member.firstName)}}')

        editor.commands.setTextSelection(1)
        await flushPromises()

        expect(emitted(input)).toEqual([])
        expect(editor.getText()).toBe('{{ member.firstName }} und {{coalesce(member.lastName,member.firstName)}}')
    })

    it('takes a chip out whole with backspace after it and keeps the text around it', async () => {
        const {input, editor} = await mountInput('A {{ member.firstName }} B')

        editor.commands.setTextSelection(4)
        editor.commands.keyboardShortcut('Backspace')

        expect(emitted(input).at(-1)).toBe('A  B')
    })

    it('takes a chip out whole with delete before it', async () => {
        const {input, editor} = await mountInput('A{{member.firstName}}{{member.lastName}}')

        editor.commands.setTextSelection(2)
        editor.commands.keyboardShortcut('Delete')

        expect(emitted(input).at(-1)).toBe('A{{member.lastName}}')
    })

    it('puts placeholders in at the end of a text nobody clicked into, a space before them, keeping the focus where it is', async () => {
        const {input, editor} = await mountInput('Name:')
        const outside = document.createElement('button')
        document.body.append(outside)
        outside.focus()

        insert(input, 'member.firstName')
        insert(input, 'member.lastName')

        expect(emitted(input).at(-1)).toBe('Name: {{member.firstName}} {{member.lastName}}')
        expect(document.activeElement).toBe(outside)
        expect(editor.isFocused).toBe(false)
        outside.remove()
    })

    it('puts placeholders in where the cursor was, one after the other', async () => {
        const {input, editor} = await mountInput('A B')
        editor.commands.focus(2)
        await flushPromises()
        editor.commands.blur()

        insert(input, 'member.firstName')
        insert(input, 'member.lastName')

        expect(emitted(input).at(-1)).toBe('A{{member.firstName}}{{member.lastName}} B')
    })

    it('turns a placeholder typed in full into a chip once its braces close', async () => {
        const {input, editor} = await mountInput('')
        editor.commands.focus('end')

        for (const typed of 'Hallo {{member.firstName}') {
            editor.view.dispatch(editor.state.tr.insertText(typed))
        }
        expect(chips(input)).toEqual([])
        editor.view.dispatch(editor.state.tr.insertText('}'))
        editor.view.dispatch(editor.state.tr.insertText('!'))

        expect(chips(input)).toEqual(['Vorname'])
        expect(emitted(input).at(-1)).toBe('Hallo {{member.firstName}}!')
    })

    it('turns a placeholder typed in front of other text into a chip and keeps the cursor behind it', async () => {
        const {input, editor} = await mountInput('abc')
        editor.commands.focus(1)

        for (const typed of '{{member.firstName}}') editor.view.dispatch(editor.state.tr.insertText(typed))

        expect(editor.state.selection.from).toBe(2)
        editor.view.dispatch(editor.state.tr.insertText('X'))
        expect(emitted(input).at(-1)).toBe('{{member.firstName}}Xabc')
    })

    it('turns a placeholder closed inside a text into a chip and keeps the cursor behind it', async () => {
        const {input, editor} = await mountInput('Hallo {{member.firstName}|welt')
        editor.commands.focus(1 + 'Hallo {{member.firstName}'.length)

        editor.view.dispatch(editor.state.tr.insertText('}'))
        editor.view.dispatch(editor.state.tr.insertText('X'))

        expect(chips(input)).toEqual(['Vorname'])
        expect(emitted(input).at(-1)).toBe('Hallo {{member.firstName}}X|welt')
    })

    it('copies several lines as one line each and pastes them back as they were', async () => {
        const {editor} = await mountInput('Erste\nZweite {{ member.lastName }}', {multiline: true})
        const copied = editor.view.someProp('clipboardTextSerializer', serialize =>
            serialize(editor.state.doc.slice(0, editor.state.doc.content.size), editor.view))

        expect(copied).toBe('Erste\nZweite {{ member.lastName }}')

        const target = await mountInput('', {multiline: true})
        const clipboardData = {
            types: ['text/plain', 'text/html'],
            getData: (type: string) => type === 'text/plain' ? copied ?? '' : '<p>Erste</p><p>Zweite</p>',
        }
        target.editor.view.someProp('handlePaste', paste =>
            paste(target.editor.view, {clipboardData} as unknown as ClipboardEvent, target.editor.state.doc.slice(0, 0)))

        expect(emitted(target.input).at(-1)).toBe('Erste\nZweite {{ member.lastName }}')
    })

    it('turns the placeholders of pasted text into chips and keeps a single line one line', async () => {
        const {input, editor} = await mountInput('')

        editor.view.pasteText('Für {{member.firstName}}\nund mehr')

        expect(emitted(input).at(-1)).toBe('Für {{member.firstName}} und mehr')
        expect(chips(input)).toEqual(['Vorname'])
    })

    it('turns the placeholders of pasted HTML into chips, marked by the labels', async () => {
        const {input, editor} = await mountInput('')

        editor.view.pasteHTML('<p>Für <b>{{member.lastName}}</b> und <span data-placeholder="x.y">x.y</span></p>')

        expect(chips(input)).toEqual(['Nachname', 'x.y'])
        expect(input.find('.placeholder-chip--unknown').text()).toBe('x.y')
        expect(emitted(input).at(-1)).toBe('Für {{member.lastName}} und {{x.y}}')
    })

    it('keeps the lines of a text that takes several', async () => {
        const {input, editor} = await mountInput('Erste\nZweite {{member.lastName}}', {multiline: true})

        expect(input.findAll('p')).toHaveLength(2)
        editor.commands.setTextSelection(editor.state.doc.content.size - 1)
        editor.commands.insertContent('!')

        expect(emitted(input).at(-1)).toBe('Erste\nZweite {{member.lastName}}!')
    })

    it('shows a text set from outside', async () => {
        const {input} = await mountInput('alt')

        await input.setProps({modelValue: 'neu {{member.lastName}}'})

        expect(chips(input)).toEqual(['Nachname'])
        expect(emitted(input)).toEqual([])
    })
})
