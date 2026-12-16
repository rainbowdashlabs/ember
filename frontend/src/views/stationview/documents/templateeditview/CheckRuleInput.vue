/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Placeholder} from '@/api/generated/schema'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import PlaceholderTextInput from './placeholderpicker/PlaceholderTextInput.vue'
import TemplateFormulaInput from './placeholderpicker/TemplateFormulaInput.vue'

/**
 * What ticks a check field or a check box: its text where the text means yes, or a condition where it holds
 * ({@link TemplateFormulaInput}), chosen under "Angekreuzt, wenn". Choosing the text takes the condition away;
 * the text is kept either way, so it is back when the condition goes.
 */
const text = defineModel<string>('text', {required: true})
const condition = defineModel<string | null>('condition', {required: true})

defineProps<{
  placeholders: Placeholder[]
  legal: boolean
  /** What the empty text shows. */
  prompt?: string
}>()

const {t} = useI18n()

type Rule = 'text' | 'condition'

const rule = ref<Rule>(condition.value === null ? 'text' : 'condition')

function choose(next: string | number | null | undefined) {
  rule.value = next === 'condition' ? 'condition' : 'text'
  if (rule.value === 'text') condition.value = null
}

const typed = computed({
  get: () => condition.value ?? '',
  set: (next: string) => {
    condition.value = next.trim().length > 0 ? next : null
  },
})
</script>

<template>
  <div class="space-y-2">
    <LabelledField :label="t('documentTemplates.checkWhen')">
      <SelectInput :model-value="rule" class="w-full" data-testid="check-rule" :aria-label="t('documentTemplates.checkWhen')"
                   @update:model-value="choose">
        <option value="text">{{ t('documentTemplates.checkByText') }}</option>
        <option value="condition">{{ t('documentTemplates.checkByCondition') }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-if="rule === 'text'" :label="t('documentTemplates.fieldText')" :help="t('documentTemplates.checkWhenHelp')">
      <PlaceholderTextInput v-model="text" :placeholders="placeholders" :legal="legal" :prompt="prompt"
                            :aria-label="t('documentTemplates.fieldText')" test-id="check-text"/>
    </LabelledField>
    <LabelledField v-else :label="t('documentTemplates.checkCondition')" :help="t('documentTemplates.checkConditionHelp')">
      <TemplateFormulaInput v-model="typed" :placeholders="placeholders" :legal="legal"
                            :aria-label="t('documentTemplates.checkCondition')" test-id="check-condition"/>
    </LabelledField>
  </div>
</template>
