/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mergeAttributes, Node} from '@tiptap/vue-3'
import {Plugin} from '@tiptap/pm/state'
import type TurndownService from 'turndown'
import type {EditorTokens} from './editorTokens'
import {replaceTemplatePlaceholders} from '@/util/placeholders'
import {escapeHtml} from '@/util/html'

/** What every key is called, from the catalogue: a map, or anything that answers like one. */
export type PlaceholderLabels = Pick<ReadonlyMap<string, string>, 'get'>

/**
 * A placeholder in a document template, shown in the editor as a chip with its label and stored as
 * `{{key}}`.
 *
 * <p>It is one atom: the cursor steps over it and a backspace takes it out whole, so nobody ends up
 * with half a key in the text. The chip carries the key and the label it was drawn with; the label is
 * only for the eye, the key is what is stored. Hovered, a chip shows how it is written, which nothing reads back.
 */
export const PlaceholderChip = Node.create({
    name: 'placeholderChip',
    group: 'inline',
    inline: true,
    atom: true,
    selectable: true,

    addAttributes() {
        return {
            key: {
                default: '',
                parseHTML: (element: HTMLElement) => element.getAttribute('data-placeholder') ?? '',
                renderHTML: (attributes: {key: string}) => ({'data-placeholder': attributes.key}),
            },
            label: {
                default: '',
                parseHTML: (element: HTMLElement) => element.textContent ?? '',
                renderHTML: () => ({}),
            },
        }
    },

    parseHTML() {
        return [{tag: 'span[data-placeholder]'}]
    },

    renderHTML({node, HTMLAttributes}) {
        return ['span', mergeAttributes(HTMLAttributes, {class: 'placeholder-chip', title: `{{${String(node.attrs.key)}}}`}),
            node.attrs.label || node.attrs.key]
    },
})

/**
 * What a click on a chip does, where an editor opens its chips: it is handed the chip's token and a way to put
 * another placeholder in its place.
 */
export type PlaceholderChipClick = (token: string, replace: (token: string) => void) => void

/** The chip extension whose chips report a click, putting the replacement in with its label. */
function clickableChip(labels: PlaceholderLabels, onChip: PlaceholderChipClick) {
    return PlaceholderChip.extend({
        addProseMirrorPlugins() {
            return [new Plugin({
                props: {
                    handleClickOn: (view, _position, node, nodePosition) => {
                        if (node.type.name !== PlaceholderChip.name) return false
                        onChip(String(node.attrs.key), token => view.dispatch(view.state.tr.replaceWith(
                            nodePosition, nodePosition + 1, node.type.create({key: token, label: labels.get(token) ?? token}))))
                        return true
                    },
                },
            })]
        },
    })
}

/**
 * Placeholders as chips in the markdown editor: stored markdown turns its `{{key}}` into chips with
 * the label the catalogue gives the key, and a chip is written back as `{{key}}`. Where a click is
 * handled, a click on a chip goes to it.
 *
 * @param labels  the label of every key, from the station's catalogue
 * @param onChip  what a click on a chip does, or nothing where chips are not opened
 */
export function placeholderTokens(labels: PlaceholderLabels, onChip?: PlaceholderChipClick): EditorTokens {
    return {
        extensions: [onChip ? clickableChip(labels, onChip) : PlaceholderChip],
        prepare: (markdown: string) => replaceTemplatePlaceholders(markdown, key =>
            `<span class="placeholder-chip" data-placeholder="${escapeHtml(key)}">${escapeHtml(labels.get(key) ?? key)}</span>`),
        extendTurndown: (turndown: TurndownService) => {
            turndown.addRule('placeholderChip', {
                filter: (node) => node.nodeName === 'SPAN' && (node as HTMLElement).hasAttribute('data-placeholder'),
                replacement: (_content, node) => `{{${(node as HTMLElement).getAttribute('data-placeholder')}}}`,
            })
        },
    }
}

/**
 * A text with its placeholders written as what they are called, for a short look at it outside the
 * editor, such as the label of a field over a PDF.
 *
 * @param text   the text with `{{key}}` in it
 * @param labels the label of every key, from the station's catalogue
 */
export function labelledText(text: string, labels: PlaceholderLabels): string {
    return replaceTemplatePlaceholders(text, key => labels.get(key) ?? key)
}

/**
 * The chip a placeholder is inserted as.
 *
 * @param key   the key it stands for
 * @param label what it is called
 */
export function placeholderContent(key: string, label: string) {
    return {type: PlaceholderChip.name, attrs: {key, label}}
}
