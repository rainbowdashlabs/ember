/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, nextTick, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import {formulaCompletion} from '@/util/formula'
import FormulaSuggestionList from './formula/FormulaSuggestionList.vue'
import FormulaProblemHint from './formula/FormulaProblemHint.vue'
import {formulaSuggestions, type FormulaReference, type FormulaSuggestion} from './formula/formulaSuggestions'

/** A field of a waiting list a formula can refer to, with the answers it can have where it has a set of them. */
interface FieldInfo {
  name: string
  type?: string
  values?: readonly string[]
}

/**
 * The score formula of a waiting list, with fields written as {@code [Feldname]}. An open bracket offers the
 * fields and the waiting times, a word offers the functions, and after {@code ==} or {@code !=} a field with a
 * set of answers offers them. A mistake is marked under the input while it is typed
 * ({@link FormulaProblemHint}).
 */
const modelValue = defineModel<string>({required: true})

const props = defineProps<{
  placeholder?: string
  fields: FieldInfo[]
  /** The id a label's `for` points to, generated where the caller gives none. */
  id?: string
}>()

const {t} = useI18n()
const generatedId = useId()
const listId = `${generatedId}-suggestions`

const WAITING_TIMES = ['wartezeit_tage', 'wartezeit_monate', 'wartezeit_quartale', 'wartezeit_jahre']

const inputRef = ref<HTMLInputElement | null>(null)
const cursor = ref<number | null>(null)
const selected = ref(0)

const references = computed<FormulaReference[]>(() => [
  ...props.fields.map(field => ({name: field.name, label: field.name, hint: field.type, values: field.values})),
  ...WAITING_TIMES.map(name => ({name, label: name, hint: t('formula.suggestion.waitingTime')})),
])

const suggestions = computed<FormulaSuggestion[]>(() => {
  if (cursor.value === null) return []
  const completion = formulaCompletion(modelValue.value.slice(0, cursor.value), 'bracketed')
  return formulaSuggestions(completion, references.value, 'bracketed', {
    function: t('formula.suggestion.function'),
    answer: t('formula.suggestion.answer'),
    signature: name => t(`formula.signature.${name}`),
  })
})

function follow() {
  cursor.value = inputRef.value?.selectionStart ?? null
  selected.value = 0
}

function onInput(event: Event) {
  modelValue.value = (event.target as HTMLInputElement).value
  follow()
}

function onKeydown(event: KeyboardEvent) {
  if (suggestions.value.length === 0) return
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    selected.value = Math.min(selected.value + 1, suggestions.value.length - 1)
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    selected.value = Math.max(selected.value - 1, 0)
  } else if (event.key === 'Enter' || event.key === 'Tab') {
    const suggestion = suggestions.value[selected.value]
    if (!suggestion) return
    event.preventDefault()
    pick(suggestion)
  } else if (event.key === 'Escape') {
    event.stopPropagation()
    cursor.value = null
  }
}

/** Puts a picked entry in place of what was typed of it, a field with its closing bracket where one follows. */
function pick(suggestion: FormulaSuggestion) {
  const text = modelValue.value
  const end = cursor.value ?? text.length
  const after = text.slice(end)
  const rest = suggestion.insert.endsWith(']') && after.startsWith(']') ? after.slice(1) : after
  const before = text.slice(0, suggestion.start) + suggestion.insert
  modelValue.value = before + rest
  cursor.value = null
  nextTick(() => {
    inputRef.value?.setSelectionRange(before.length, before.length)
    inputRef.value?.focus()
  })
}

function onBlur() {
  cursor.value = null
}
</script>

<template>
  <div class="space-y-1">
    <div class="relative">
      <input
        :id="id ?? generatedId"
        ref="inputRef"
        :value="modelValue"
        :placeholder="placeholder"
        class="w-full rounded-theme border border-bg-light-accent dark:border-bg-dark-accent bg-bg-light dark:bg-bg-dark text-(--text) px-3 py-1.5 text-sm outline-none focus:border-primary focus:ring-1 focus:ring-primary transition-colors duration-150 disabled:opacity-50 disabled:cursor-not-allowed font-mono"
        type="text"
        role="combobox"
        :aria-expanded="suggestions.length > 0"
        :aria-controls="listId"
        aria-autocomplete="list"
        :aria-activedescendant="suggestions.length > 0 ? `${listId}-${selected}` : undefined"
        @input="onInput"
        @keydown="onKeydown"
        @click="follow"
        @keyup.left="follow"
        @keyup.right="follow"
        @blur="onBlur"
      />
      <FormulaSuggestionList :id="listId" :suggestions="suggestions" :selected="selected" @pick="pick"/>
    </div>
    <FormulaProblemHint :formula="modelValue" syntax="bracketed"/>
  </div>
</template>
