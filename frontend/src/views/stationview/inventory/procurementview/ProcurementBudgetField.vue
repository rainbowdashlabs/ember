/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {EventBudgetChoice, ProcurementResponse} from '@/api/generated/schema'
import {procurement} from '@/api'
import {eventBudgetLabel} from '@/components/finance/eventBudgets'
import {procurementBudgetLabel} from './procurementFinances'

/**
 * Chooses the budget an order is ordered against among the budgets of this and later financial years the reader owns,
 * or any of them for a finance manager, or none. A budget chosen before that the reader does not see is kept unless
 * they pick something else; one they see but may not choose any more, such as one of a past year, stays offered by its
 * name. Saving waits for a change.
 */
const props = defineProps<{
  entry: ProcurementResponse
  running: boolean
}>()

const emit = defineEmits<{
  act: [change: () => Promise<unknown>]
}>()

const {t} = useI18n()
const KEEP = 'keep'
const NONE = ''

const choices = ref<EventBudgetChoice[]>([])
const keepsHidden = computed(() => props.entry.budget !== null && !props.entry.budget.readable)
/** The budget chosen now where the reader sees it but it is no choice of theirs, offered so it stays as it is. */
const currentBeyondChoices = computed(() => {
  const budget = props.entry.budget
  if (!budget?.readable || budget.budgetId == null) return null
  return choices.value.some(choice => choice.budgetId === budget.budgetId) ? null : budget
})
const initial = computed(() => {
  if (keepsHidden.value) return KEEP
  const budgetId = props.entry.budget?.budgetId
  return budgetId == null ? NONE : String(budgetId)
})
const selection = ref(initial.value)
const changed = computed(() => selection.value !== initial.value && selection.value !== KEEP)

function save() {
  const budgetId = selection.value === NONE ? null : Number(selection.value)
  emit('act', () => procurement.chooseBudget(props.entry.id, budgetId))
}

onMounted(() => {
  void procurement.listBudgetChoices()
    .then(loaded => { choices.value = loaded })
    .catch(() => { choices.value = [] })
})
</script>

<template>
  <LabelledField :label="t('procurement.budget')" :help="t('procurement.budgetPickHint')">
    <div class="flex gap-2">
      <SelectInput v-model="selection" data-testid="procurement-budget-select">
        <option v-if="keepsHidden" :value="KEEP">{{ t('procurement.budgetKeepHidden') }}</option>
        <option :value="NONE">{{ t('procurement.budgetNoneOption') }}</option>
        <option v-if="currentBeyondChoices" :value="String(currentBeyondChoices.budgetId)">{{ procurementBudgetLabel(currentBeyondChoices, t) }}</option>
        <option v-for="choice in choices" :key="choice.budgetId" :value="String(choice.budgetId)">{{ eventBudgetLabel(choice, t) }}</option>
      </SelectInput>
      <PrimaryButton :disabled="running || !changed" data-testid="procurement-budget-save" @click="save">
        {{ t('common.save') }}
      </PrimaryButton>
    </div>
    <MutedText v-if="choices.length === 0" tag="p" size="sm" data-testid="procurement-budget-no-choices">{{ t('procurement.budgetNoChoices') }}</MutedText>
  </LabelledField>
</template>
