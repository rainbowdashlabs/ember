/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import type {Placeholder} from '@/api/generated/schema'
import {checkValuesOf, keptCheckValue} from './checkValues'

/**
 * The value a check field or a check box compares its filled text with. Where the text is one placeholder of
 * a choice or a gender question, its answers are offered to pick from; any other text takes a typed value.
 * Left empty, the check ticks on any text meaning yes.
 *
 * <p>A value kept from before that the answers no longer hold stays offered, so opening the template does
 * not lose it unseen. A typed value keeps its blanks while it is typed; the server strips them.
 */
const value = defineModel<string | null>({required: true})

const props = defineProps<{
  /** The text of the check, which decides whether there are answers to pick from. */
  text: string | null
  placeholders: readonly Placeholder[]
}>()

const {t} = useI18n()

const values = computed(() => checkValuesOf(props.text, props.placeholders))
const offered = computed(() => {
  const answers = values.value ?? []
  const kept = value.value
  return kept && !answers.includes(kept) ? [...answers, kept] : answers
})

function choose(next: string | number | null | undefined) {
  value.value = keptCheckValue(next === null || next === undefined ? null : String(next))
}

function type(next: string | undefined) {
  value.value = next ? next : null
}
</script>

<template>
  <LabelledField :label="t('documentTemplates.checkEquals')" :help="t('documentTemplates.checkEqualsHelp')">
    <SelectInput v-if="values" :model-value="value ?? ''" class="w-full" data-testid="check-value-select"
                 @update:model-value="choose">
      <option value="">{{ t('documentTemplates.checkEqualsUnset') }}</option>
      <option v-for="answer in offered" :key="answer" :value="answer">{{ answer }}</option>
    </SelectInput>
    <TextInput v-else :model-value="value ?? ''" data-testid="check-value-text" @update:model-value="type"/>
  </LabelledField>
</template>
