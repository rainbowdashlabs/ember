/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mergeAttributes, type JSONContent} from '@tiptap/vue-3'
import type {EditorState, Transaction} from '@tiptap/pm/state'
import {PlaceholderChip} from '@/components/input/markdowneditor/placeholderChip'
import {placeholderExpressionKeys, placeholderOfToken, templateTextSegments} from '@/util/placeholders'
import type {ChipLabels} from './placeholderLabelsContext'

/**
 * A placeholder of a template text as a chip, as the markdown editor draws one, which also keeps the text it was
 * written as, so a text nobody changed is written back exactly as it came. A placeholder the catalogue has no
 * label for, or a function with such a key, is drawn as a chip of its own colour. Backspace before a chip and
 * delete after one take it out whole, whatever the browser would do with the cursor beside it. As plain text a
 * chip reads as it is written, and hovered it shows that text.
 */
export const TemplateTextChip = PlaceholderChip.extend({
    addAttributes() {
        return {
            ...this.parent?.(),
            raw: {default: null, rendered: false},
            unknown: {default: false, rendered: false},
        }
    },

    addKeyboardShortcuts() {
        const removeBeside = (before: boolean) => () => {
            const {selection} = this.editor.state
            if (!selection.empty) return false
            const node = before ? selection.$from.nodeBefore : selection.$from.nodeAfter
            if (node?.type.name !== this.name) return false
            const from = before ? selection.from - node.nodeSize : selection.from
            return this.editor.commands.deleteRange({from, to: from + node.nodeSize})
        }
        return {Backspace: removeBeside(true), Delete: removeBeside(false)}
    },

    renderText({node}) {
        return chipText(node.attrs as ChipAttrs)
    },

    renderHTML({node, HTMLAttributes}) {
        const unknown = node.attrs.unknown === true
        return ['span', mergeAttributes(HTMLAttributes, {
            class: unknown ? 'placeholder-chip placeholder-chip--unknown' : 'placeholder-chip',
            'data-unknown': unknown ? 'true' : null,
            title: chipText(node.attrs as ChipAttrs),
        }), node.attrs.label || node.attrs.key]
    },
})

/** What a chip holds. */
interface ChipAttrs {
    key?: unknown
    raw?: unknown
}

/** A chip as the text it was written as, or as its token in braces where it was inserted. */
function chipText(attrs: ChipAttrs | undefined): string {
    const raw = attrs?.raw
    return typeof raw === 'string' ? raw : `{{${String(attrs?.key ?? '')}}}`
}

/**
 * How a placeholder is shown: by its label, or by its token where it has none. It is unknown once the catalogue
 * is read and one of its keys has no label there.
 *
 * @param token  the token of the placeholder
 * @param labels the labels, and whether the catalogue is read
 */
export function chipLook(token: string, labels: ChipLabels): {label: string, unknown: boolean} {
    const keys = placeholderExpressionKeys(placeholderOfToken(token))
    return {
        label: labels.labels.get(token) ?? token,
        unknown: labels.loaded && keys.some(key => labels.labels.get(key) === undefined),
    }
}

/**
 * The chip a placeholder is drawn as.
 *
 * @param token  the token it stands for
 * @param raw    the text it was written as, or null for one inserted now
 * @param labels the labels, and whether the catalogue is read
 */
export function templateChip(token: string, raw: string | null, labels: ChipLabels): JSONContent {
    return {type: TemplateTextChip.name, attrs: {key: token, raw, ...chipLook(token, labels)}}
}

/**
 * One line of a template text as the content of a paragraph: its plain text, and a chip for each placeholder.
 *
 * @param line   the line
 * @param labels the labels, and whether the catalogue is read
 */
export function lineContent(line: string, labels: ChipLabels): JSONContent[] {
    return templateTextSegments(line).map(segment => segment.kind === 'text'
        ? {type: 'text', text: segment.text}
        : templateChip(segment.token, segment.raw, labels))
}

/**
 * A template text as the document of the input: one paragraph, or one for each line where the text takes
 * several.
 *
 * @param text      the text
 * @param labels    the labels, and whether the catalogue is read
 * @param multiline whether the text takes several lines
 */
export function templateTextDoc(text: string, labels: ChipLabels, multiline: boolean): JSONContent {
    const lines = multiline ? text.split('\n') : [text]
    return {
        type: 'doc',
        content: lines.map(line => {
            const content = lineContent(line, labels)
            return content.length > 0 ? {type: 'paragraph', content} : {type: 'paragraph'}
        }),
    }
}

/**
 * The text a document of the input holds: its plain text, each chip as the text it was written as or as its
 * token in braces, and the paragraphs one line each.
 *
 * @param doc the document
 */
export function templateTextOf(doc: JSONContent): string {
    return (doc.content ?? []).map(paragraph => (paragraph.content ?? []).map(node => {
        if (node.type === 'text') return node.text ?? ''
        if (node.type === TemplateTextChip.name) return chipText(node.attrs)
        return ''
    }).join('')).join('\n')
}

/**
 * The changes that bring a document of the input in line with its labels: a placeholder written out in full in
 * its text, typed or pasted, becomes a chip in place of just those characters, and every chip shows its label and
 * whether it is unknown as the labels are now. A cursor right behind the closing braces stays behind the chip.
 *
 * @param state  the editor's state
 * @param labels the labels, and whether the catalogue is read
 * @returns the transaction, or null where the document is in line already
 */
export function chipsInLine(state: EditorState, labels: ChipLabels): Transaction | null {
    const transaction = state.tr
    const written: {from: number, to: number, chip: JSONContent}[] = []
    state.doc.descendants((node, position) => {
        if (node.isText) {
            written.push(...placeholdersIn(node.text ?? '', position, labels))
            return
        }
        if (node.type.name !== TemplateTextChip.name) return
        const look = chipLook(String(node.attrs.key), labels)
        if (look.label === node.attrs.label && look.unknown === node.attrs.unknown) return
        transaction.setNodeMarkup(position, undefined, {...node.attrs, ...look})
    })
    for (const {from, to, chip} of written.reverse()) {
        transaction.replaceWith(from, to, state.schema.nodeFromJSON(chip))
    }
    return transaction.docChanged ? transaction : null
}

/** Where a text written out in full holds placeholders, each with the chip it becomes. */
function placeholdersIn(text: string, position: number, labels: ChipLabels): {from: number, to: number, chip: JSONContent}[] {
    if (!text.includes('{{')) return []
    const found: {from: number, to: number, chip: JSONContent}[] = []
    let offset = 0
    for (const segment of templateTextSegments(text)) {
        const length = segment.kind === 'text' ? segment.text.length : segment.raw.length
        if (segment.kind === 'placeholder') {
            found.push({from: position + offset, to: position + offset + length, chip: templateChip(segment.token, segment.raw, labels)})
        }
        offset += length
    }
    return found
}

/**
 * Copied content of the input as the text it stands for: its chips as written, and one line per paragraph, so a
 * copy pasted back in reads as it did.
 *
 * @param content the copied nodes, paragraphs or the inline content of one
 */
export function copiedText(content: JSONContent[]): string {
    const paragraphs = content.some(node => node.type === 'paragraph') ? content : [{type: 'paragraph', content}]
    return templateTextOf({type: 'doc', content: paragraphs})
}
