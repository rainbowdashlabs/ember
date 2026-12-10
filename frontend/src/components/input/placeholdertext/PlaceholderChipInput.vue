/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, watch} from 'vue'
import {EditorContent, Extension, Node, useEditor, type JSONContent} from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import Placeholder from '@tiptap/extension-placeholder'
import {Fragment, Slice, type Schema} from '@tiptap/pm/model'
import {Plugin} from '@tiptap/pm/state'
import type {PlaceholderLabels} from '@/components/input/markdowneditor/placeholderChip'
import {BORDERED_BOX_CLASSES} from '@/components/input/inputClasses'
import {NO_LABELS, injectPlaceholderLabels, type ChipLabels} from './placeholderLabelsContext'
import {TemplateTextChip, chipsInLine, copiedText, lineContent, templateChip, templateTextDoc, templateTextOf} from './templateText'

/**
 * A template text that takes placeholders, such as the text of a PDF field or the title of a template, with
 * every placeholder shown as a chip by its label: a key by the label of its value, a function by its words and
 * the labels of its keys. What is stored stays the text with {@code {{token}}} in it, and a text nobody changed
 * comes back exactly as it went in.
 *
 * <p>A chip is one piece: the cursor steps over it and a backspace or delete takes it out whole. A placeholder
 * typed or pasted in full becomes a chip as soon as its braces close. Once the catalogue is read, a placeholder
 * it does not know shows as a chip of its own colour; text written like a function that cannot be read stays
 * text. Every paste is taken as plain text, and a single line takes no line breaks.
 *
 * <p>The labels come from the editor above ({@link injectPlaceholderLabels}) unless given. {@link insert} puts a
 * placeholder where the cursor was, or at the end of a text nobody has clicked into yet, a space before it where
 * the text does not end in one; either way the focus stays where it is, so a picker that closes on losing the
 * focus stays open for the next one.
 */
const text = defineModel<string>({required: true})

const props = withDefaults(defineProps<{
  /** The label of every token; the editor's above where left out. */
  labels?: PlaceholderLabels
  /** Whether the text takes several lines. */
  multiline?: boolean
  /** What the empty input shows. */
  prompt?: string
  /** What the input is called for a screen reader, usually the label of its field. */
  ariaLabel?: string
  /** The test id of the editable text. */
  testId?: string
}>(), {labels: undefined, multiline: false, prompt: '', ariaLabel: undefined, testId: undefined})

const injected = injectPlaceholderLabels()
const chipLabels = computed<ChipLabels>(() =>
  props.labels ? {labels: props.labels, loaded: true} : injected?.value ?? NO_LABELS)

const TemplateDoc = Node.create({name: 'doc', topNode: true, content: props.multiline ? 'paragraph+' : 'paragraph'})

/** Keeps the chips in line with the text and the labels after every change, typed, pasted or inserted. */
const ChipsInLine = Extension.create({
  name: 'chipsInLine',
  addProseMirrorPlugins() {
    return [new Plugin({
      appendTransaction: (transactions, _old, state) =>
        transactions.some(transaction => transaction.docChanged) ? chipsInLine(state, chipLabels.value) : null,
    })]
  },
})

let worked = false

const editor = useEditor({
  extensions: [
    StarterKit.configure({
      blockquote: false, bold: false, bulletList: false, code: false, codeBlock: false, document: false,
      dropcursor: false, gapcursor: false, hardBreak: false, heading: false, horizontalRule: false, italic: false,
      listItem: false, listKeymap: false, link: false, orderedList: false, strike: false, underline: false,
      trailingNode: false,
    }),
    TemplateDoc,
    TemplateTextChip,
    ChipsInLine,
    Placeholder.configure({placeholder: () => props.prompt}),
  ],
  content: templateTextDoc(text.value, chipLabels.value, props.multiline),
  editorProps: {
    attributes: () => ({
      class: 'placeholder-text-editor flex-1 px-3 py-2',
      role: 'textbox',
      'aria-multiline': String(props.multiline),
      ...(props.prompt ? {'aria-placeholder': props.prompt} : {}),
      ...(props.ariaLabel ? {'aria-label': props.ariaLabel} : {}),
      ...(props.testId ? {'data-testid': props.testId} : {}),
    }),
    handleKeyDown: (_view, event) => !props.multiline && event.key === 'Enter',
    handlePaste: (view, event) => {
      const plain = event.clipboardData?.getData('text/plain')
      if (!plain || !event.clipboardData?.types.includes('text/html')) return false
      view.pasteText(plain)
      return true
    },
    clipboardTextParser: (pasted, _context, _plain, view) => pastedSlice(pasted, view.state.schema),
    clipboardTextSerializer: slice => copiedText(slice.content.toJSON() as JSONContent[] | null ?? []),
  },
  onFocus: () => {
    worked = true
  },
  onSelectionUpdate: ({editor: changed}) => {
    if (changed.isFocused) worked = true
  },
  onUpdate: ({editor: changed}) => {
    const next = templateTextOf(changed.getJSON())
    if (next !== text.value) text.value = next
  },
})

/** Pasted text with its placeholders as chips, as one line where the text takes one. */
function pastedSlice(pasted: string, schema: Schema): Slice {
  if (!props.multiline) {
    const inline = lineContent(pasted.replace(/\r?\n/g, ' '), chipLabels.value)
    return new Slice(Fragment.fromArray(inline.map(node => schema.nodeFromJSON(node))), 0, 0)
  }
  const paragraphs: JSONContent[] = pasted.split(/\r?\n/).map(line => {
    const content = lineContent(line, chipLabels.value)
    return content.length > 0 ? {type: 'paragraph', content} : {type: 'paragraph'}
  })
  return new Slice(Fragment.fromArray(paragraphs.map(node => schema.nodeFromJSON(node))), 1, 1)
}

/**
 * Puts a placeholder in where the cursor was, or at the end where nobody has worked in the text yet, without
 * taking the focus. The cursor moves behind it, so the next one follows.
 *
 * @param token the token of the placeholder, a key with its format or a function
 */
function insert(token: string) {
  const current = editor.value
  if (!current) return
  const chip = templateChip(token, null, chipLabels.value)
  if (worked) {
    current.chain().insertContentAt(current.state.selection.to, chip).run()
    return
  }
  const end = current.state.doc.content.size - 1
  const gap = text.value.length > 0 && !/\s$/.test(text.value)
  current.chain().insertContentAt(end, gap ? [{type: 'text', text: ' '}, chip] : chip).run()
}

watch(text, value => {
  const current = editor.value
  if (!current || templateTextOf(current.getJSON()) === value) return
  current.commands.setContent(templateTextDoc(value, chipLabels.value, props.multiline), {emitUpdate: false})
})

watch(chipLabels, labels => {
  const current = editor.value
  const transaction = current ? chipsInLine(current.state, labels) : null
  if (!current || !transaction) return
  current.view.dispatch(transaction.setMeta('addToHistory', false))
})

defineExpose({insert})
</script>

<template>
  <EditorContent :editor="editor" :class="['placeholder-text-input flex min-w-0 flex-col', BORDERED_BOX_CLASSES]"/>
</template>
