/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, defineAsyncComponent, ref, useTemplateRef, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Placeholder} from '@/api/generated/schema'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import {formulaAsStoredText, readsAsFormula, textAsFormula} from '@/util/templateFormulas'
import PlaceholderPopover from './PlaceholderPopover.vue'
import TemplateFormulaInput from './TemplateFormulaInput.vue'
import {ifSourceOf} from './useIfDialog'

/**
 * The dialog of a text picked by a condition. It holds texts of this kind itself, so it is loaded when it is
 * first needed, which keeps the two from importing each other.
 */
const IfDialog = defineAsyncComponent(() => import('./IfDialog.vue'))

/**
 * A one line text that takes placeholders, such as the title of a template, its placeholders shown as chips
 * ({@link PlaceholderChipInput}), with the picker beside it putting a placeholder where the cursor was. Where
 * the room is narrow, such as the settings of a field beside the page, the picker sits under the text so the
 * text keeps the whole width.
 *
 * <p>Beside the picker, "Wenn …" puts in a text a condition picks ({@code {{if(...)}}}), and a click on such a
 * chip opens it again in the same dialog.
 *
 * <p>A switch above the text writes it as a formula instead ({@link TemplateFormulaInput}), with keys typed by
 * their names, such as {@code join(", ", Straße, Ort)}. What is stored stays a text: a formula that only puts
 * texts and keys together as that text, any other as one placeholder ({@link formulaAsStoredText}). The switch
 * starts on a formula where the text is one function placeholder and nothing else, and a click on a function
 * chip turns it on. Inside the dialog of a condition ({@code conditional} false) neither is offered.
 */
const text = defineModel<string>({required: true})

const props = withDefaults(defineProps<{
  placeholders: Placeholder[]
  legal: boolean
  /** What the empty field shows. */
  prompt?: string
  /** What the field is called, for a screen reader. */
  ariaLabel?: string
  /** The test id of the editable text. */
  testId?: string
  /** Whether a text picked by a condition can be put in; the texts within that dialog take none. */
  conditional?: boolean
}>(), {prompt: undefined, ariaLabel: undefined, testId: undefined, conditional: true})

const {t} = useI18n()
const input = useTemplateRef<InstanceType<typeof PlaceholderChipInput>>('input')

const TEXT = 'text'
const FORMULA = 'formula'

const asFormula = ref(props.conditional && readsAsFormula(text.value))
const formula = ref(textAsFormula(text.value))

const mode = computed({
  get: () => asFormula.value ? FORMULA : TEXT,
  set: value => {
    if (value === FORMULA) formula.value = textAsFormula(text.value)
    asFormula.value = value === FORMULA
  },
})

watch(formula, value => {
  if (!asFormula.value) return
  const stored = formulaAsStoredText(value)
  if (stored !== text.value) text.value = stored
})

watch(text, value => {
  if (!asFormula.value || formulaAsStoredText(formula.value) === value) return
  asFormula.value = readsAsFormula(value)
  formula.value = textAsFormula(value)
})

const ifOpen = ref(false)
const ifSource = ref<string | null>(null)
const ifPosition = ref<number | null>(null)

function newIf() {
  ifSource.value = null
  ifPosition.value = null
  ifOpen.value = true
}

function openChip(token: string, position: number) {
  const source = ifSourceOf(token)
  if (source === null) {
    if (props.conditional && readsAsFormula(`{{${token}}}`)) mode.value = FORMULA
    return
  }
  ifSource.value = source
  ifPosition.value = position
  ifOpen.value = true
}

function saveIf(token: string) {
  if (ifPosition.value === null) input.value?.insert(token)
  else input.value?.replaceChip(ifPosition.value, token)
}
</script>

<template>
  <div class="@container space-y-1">
    <div v-if="conditional" class="flex justify-end">
      <ToggleSwitch v-model="mode" :option-a="TEXT" :option-b="FORMULA" :label-a="t('documentTemplates.textModeText')"
                    :label-b="t('documentTemplates.textModeFormula')"
                    data-testid="text-mode"/>
    </div>
    <TemplateFormulaInput v-if="conditional && asFormula" v-model="formula" :placeholders="placeholders" :legal="legal"
                          :prompt="t('documentTemplates.formulaPrompt')" :aria-label="ariaLabel" :test-id="testId"/>
    <div v-else class="flex flex-col items-end gap-1 @md:flex-row @md:items-center @md:gap-2">
      <PlaceholderChipInput ref="input" v-model="text" class="w-full @md:flex-1" :prompt="prompt" :aria-label="ariaLabel"
                            :test-id="testId" @chip="openChip"/>
      <div class="flex shrink-0 items-center gap-1">
        <SecondaryButton v-if="conditional" :icon="['fas', 'code-branch']" data-testid="if-insert" @click="newIf">
          {{ t('documentTemplates.ifInsert') }}
        </SecondaryButton>
        <PlaceholderPopover :placeholders="placeholders" :legal="legal" @pick="choice => input?.insert(choice.key)"/>
      </div>
    </div>
    <IfDialog v-if="conditional && ifOpen" v-model="ifOpen" :placeholders="placeholders" :legal="legal" :source="ifSource"
              @save="saveIf"/>
  </div>
</template>
