/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Placeholder} from '@/api/generated/schema'
import Modal from '@/components/feedback/Modal.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {formulaProblem} from '@/util/formula'
import {formulaAsText, ifParts, ifToken, textAsFormula} from '@/util/templateFormulas'
import PlaceholderTextInput from './PlaceholderTextInput.vue'
import TemplateFormulaInput from './TemplateFormulaInput.vue'

/**
 * A text a condition picks, written {@code {{if(condition, then, otherwise)}}}: the condition as a formula with
 * its placeholders as chips, and what is printed where it holds and where it does not as a text with
 * placeholders, like any other text of the template. A part that does more than put texts and placeholders
 * together, written by hand, stays a formula. Without an otherwise nothing is printed where the condition does
 * not hold.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  placeholders: Placeholder[]
  legal: boolean
  /** What stands between the parentheses of the `if` being changed, or null for a new one. */
  source: string | null
}>()

const emit = defineEmits<{save: [token: string]}>()

const {t} = useI18n()

/** One part as it is edited: as a text with placeholders where it is one, as a formula otherwise. */
interface Part {
  asText: boolean
  value: string
}

function partOf(formula: string | null): Part {
  if (formula === null) return {asText: true, value: ''}
  const text = formulaAsText(formula)
  return text === null ? {asText: false, value: formula} : {asText: true, value: text}
}

function formulaOf(part: Part): string | null {
  if (part.value.trim() === '') return null
  return part.asText ? textAsFormula(part.value) : part.value
}

const condition = ref('')
const then = ref<Part>(partOf(null))
const otherwise = ref<Part>(partOf(null))

watch(open, isOpen => {
  if (!isOpen) return
  const parts = props.source === null ? null : ifParts(props.source)
  condition.value = parts?.condition ?? ''
  then.value = partOf(parts?.then ?? null)
  otherwise.value = partOf(parts?.otherwise ?? null)
}, {immediate: true})

const readable = computed(() => condition.value.trim() !== '' && formulaProblem(condition.value, 'keys') === null
  && (then.value.asText || formulaProblem(then.value.value, 'keys') === null)
  && (otherwise.value.asText || formulaProblem(otherwise.value.value, 'keys') === null))

function save() {
  emit('save', ifToken({
    condition: condition.value.trim(),
    then: formulaOf(then.value) ?? '""',
    otherwise: formulaOf(otherwise.value),
  }))
  open.value = false
}
</script>

<template>
  <Modal v-model="open" size="xl">
    <div class="space-y-4" data-testid="if-dialog">
      <SubHeader>{{ t('documentTemplates.ifTitle') }}</SubHeader>
      <LabelledField :label="t('documentTemplates.ifCondition')" :help="t('documentTemplates.ifConditionHelp')">
        <TemplateFormulaInput v-model="condition" :placeholders="placeholders" :legal="legal"
                              :aria-label="t('documentTemplates.ifCondition')" test-id="if-condition"/>
      </LabelledField>
      <LabelledField :label="t('documentTemplates.ifThen')">
        <PlaceholderTextInput v-if="then.asText" v-model="then.value" :placeholders="placeholders" :legal="legal" :conditional="false"
                              :aria-label="t('documentTemplates.ifThen')" test-id="if-then"/>
        <TemplateFormulaInput v-else v-model="then.value" :placeholders="placeholders" :legal="legal"
                              :aria-label="t('documentTemplates.ifThen')" test-id="if-then"/>
      </LabelledField>
      <LabelledField :label="t('documentTemplates.ifOtherwise')" :help="t('documentTemplates.ifOtherwiseHelp')">
        <PlaceholderTextInput v-if="otherwise.asText" v-model="otherwise.value" :placeholders="placeholders" :conditional="false"
                              :legal="legal" :aria-label="t('documentTemplates.ifOtherwise')" test-id="if-otherwise"/>
        <TemplateFormulaInput v-else v-model="otherwise.value" :placeholders="placeholders" :legal="legal"
                              :aria-label="t('documentTemplates.ifOtherwise')" test-id="if-otherwise"/>
      </LabelledField>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!readable" data-testid="if-save" @click="save">{{ t('documentTemplates.ifApply') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
