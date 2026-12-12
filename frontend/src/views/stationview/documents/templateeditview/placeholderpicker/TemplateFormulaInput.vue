/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId, useTemplateRef, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Placeholder} from '@/api/generated/schema'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import FormulaSuggestionList from '@/components/input/formula/FormulaSuggestionList.vue'
import FormulaProblemHint from '@/components/input/formula/FormulaProblemHint.vue'
import {formulaSuggestions, type FormulaReference, type FormulaSuggestion} from '@/components/input/formula/formulaSuggestions'
import {formulaCompletion} from '@/util/formula'
import {chipTextAsFormula, formulaAsChipText} from '@/util/templateFormulas'
import PlaceholderPopover from './PlaceholderPopover.vue'

/**
 * A formula of a template, such as the condition of a check field, with its placeholders shown as chips like in
 * every other text of the template. A word typed offers the placeholders by their labels and the functions;
 * after {@code ==} or {@code !=} a placeholder with a set of answers offers them. A picked placeholder goes in as
 * a chip, and the picker beside the input puts one where the cursor is. What is stored is the formula with bare
 * keys, as the server reads it; a mistake is marked under the input while it is typed.
 */
const formula = defineModel<string>({required: true})

const props = defineProps<{
  placeholders: Placeholder[]
  legal: boolean
  /** What the empty input shows. */
  prompt?: string
  /** What the input is called for a screen reader. */
  ariaLabel?: string
  /** The test id of the editable text. */
  testId?: string
}>()

const {t} = useI18n()
const listId = `${useId()}-suggestions`
const input = useTemplateRef<InstanceType<typeof PlaceholderChipInput>>('input')

const chipText = ref(formulaAsChipText(formula.value))
const before = ref<string | null>(null)
const selected = ref(0)

watch(chipText, text => {
  const next = chipTextAsFormula(text)
  if (next !== formula.value) formula.value = next
})

watch(formula, value => {
  if (chipTextAsFormula(chipText.value) !== value) chipText.value = formulaAsChipText(value)
})

const references = computed<FormulaReference[]>(() => props.placeholders.filter(placeholder => placeholder.offered).map(placeholder => ({
  name: placeholder.key,
  label: placeholder.label,
  hint: placeholder.path.slice(0, -1).join(' › '),
  values: placeholder.values,
})))

const typed = computed(() => before.value === null ? null : chipTextAsFormula(before.value))

const suggestions = computed<FormulaSuggestion[]>(() => {
  if (typed.value === null) return []
  return formulaSuggestions(formulaCompletion(typed.value, 'keys'), references.value, 'keys', {
    function: t('formula.suggestion.function'),
    answer: t('formula.suggestion.answer'),
    signature: name => t(`formula.signature.${name}`),
  })
})

const combobox = computed(() => ({
  list: listId,
  expanded: suggestions.value.length > 0,
  active: suggestions.value.length > 0 ? `${listId}-${selected.value}` : undefined,
}))

function onCaret(text: string) {
  before.value = text
  selected.value = 0
}

/** Puts a picked entry in place of what was typed of it: a placeholder as a chip, anything else as text. */
function pick(suggestion: FormulaSuggestion) {
  const count = (typed.value?.length ?? 0) - suggestion.start
  input.value?.replaceBefore(count, suggestion.reference ? {token: suggestion.reference} : {text: suggestion.insert})
  before.value = null
}

function onKeydown(event: KeyboardEvent): boolean {
  if (suggestions.value.length === 0) return false
  if (event.key === 'ArrowDown') {
    selected.value = Math.min(selected.value + 1, suggestions.value.length - 1)
    return true
  }
  if (event.key === 'ArrowUp') {
    selected.value = Math.max(selected.value - 1, 0)
    return true
  }
  if (event.key === 'Enter' || event.key === 'Tab') {
    const suggestion = suggestions.value[selected.value]
    if (suggestion) pick(suggestion)
    return suggestion !== undefined
  }
  if (event.key === 'Escape') {
    event.stopPropagation()
    before.value = null
    return true
  }
  return false
}
</script>

<template>
  <div class="space-y-1">
    <div class="@container">
      <div class="flex flex-col items-end gap-1 @md:flex-row @md:items-center @md:gap-2">
        <div class="relative w-full min-w-0 @md:flex-1" @focusout="before = null">
          <PlaceholderChipInput ref="input" v-model="chipText" :prompt="prompt" :aria-label="ariaLabel" :test-id="testId"
                                :keydown="onKeydown" :combobox="combobox" @caret="onCaret"/>
          <FormulaSuggestionList :id="listId" :suggestions="suggestions" :selected="selected" @pick="pick"/>
        </div>
        <PlaceholderPopover :placeholders="placeholders" :legal="legal" @pick="choice => input?.insert(choice.key)"/>
      </div>
    </div>
    <FormulaProblemHint :formula="formula" syntax="keys"/>
  </div>
</template>
