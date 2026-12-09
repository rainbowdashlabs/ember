/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {EventBudget, EventBudgetChoice} from '@/api/generated/schema'
import {chooseEventBudget, listEventBudgetChoices, type EventBudgetOwner} from '@/api/finance'
import Alert from '@/components/feedback/Alert.vue'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {useDialogForm} from '@/composables/useDialogForm'
import {eventBudgetLabel} from './eventBudgets'

/**
 * Chooses the budget an appointment or event group spends among the budgets of its financial year the reader owns or
 * reads, or none. A budget sharing its category with another budget of the year is marked, since its use would not be
 * the appointment's alone. For a part of an event group, none means it spends the group's budget. A budget chosen
 * before that the reader does not see is kept unless they pick something else, and saving waits for a change.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  owner: EventBudgetOwner
  /** The budget chosen now, whose id the dialog starts with. */
  current: EventBudget
  onChosen: (budget: EventBudget) => Promise<void> | void
}>()

const {t} = useI18n()
const KEEP = 'keep'
type Selection = number | null | typeof KEEP

const choices = ref<EventBudgetChoice[]>([])
const selection = ref<Selection>(null)
const initial = ref<Selection>(null)
const keepsHidden = computed(() => props.current.linked && props.current.budget === null && !props.current.fromGroup)
const picked = computed(() => choices.value.find(choice => choice.budgetId === selection.value) ?? null)
const changed = computed(() => selection.value !== initial.value)
const noneLabel = computed(() => props.owner.kind === 'event' && props.current.fromGroup
  ? t('finance.budgets.event.noneOwnOption')
  : t('finance.budgets.event.noneOption'))
const selectionValue = computed({
  get: () => selection.value,
  set: (value: string | number | null | undefined) => {
    if (value === KEEP) selection.value = KEEP
    else selection.value = value === null || value === undefined || value === '' ? null : Number(value)
  },
})

function startingSelection(): Selection {
  if (keepsHidden.value) return KEEP
  return props.current.fromGroup ? null : props.current.budget?.budget.id ?? null
}

const {running, failure, run: choose} = useDialogForm(open, async () => {
  initial.value = startingSelection()
  selection.value = initial.value
  choices.value = await listEventBudgetChoices(props.owner)
}, async () => {
  const chosen = selection.value
  if (chosen === KEEP || !changed.value) return false
  return chooseEventBudget(props.owner, chosen)
}, chosen => props.onChosen(chosen))
</script>

<template>
  <FormDialog v-model="open" :title="t(`finance.budgets.event.dialogTitle.${owner.kind}`)" :submit-label="t('common.save')" :failure="failure"
              :running="running" :disabled="!changed" submit-testid="event-budget-save" @submit="choose">
    <MutedText tag="p" size="sm">{{ t(`finance.budgets.event.dialogHint.${owner.kind}`) }}</MutedText>
    <LabelledField :label="t('finance.budgets.event.title')">
      <SelectInput v-model="selectionValue" data-testid="event-budget-select">
        <option v-if="keepsHidden" :value="KEEP">{{ t('finance.budgets.event.keepHidden') }}</option>
        <option :value="null">{{ noneLabel }}</option>
        <option v-for="choice in choices" :key="choice.budgetId" :value="choice.budgetId">{{ eventBudgetLabel(choice, t) }}</option>
      </SelectInput>
    </LabelledField>
    <MutedText v-if="choices.length === 0" tag="p" size="sm" data-testid="event-budget-no-choices">{{ t('finance.budgets.event.noChoices') }}</MutedText>
    <Alert v-if="picked?.sharesCategory" variant="info" data-testid="event-budget-shares-hint">{{ t('finance.budgets.event.sharesCategory') }}</Alert>
  </FormDialog>
</template>
