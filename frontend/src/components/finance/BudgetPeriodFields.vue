/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import {BudgetInterval} from '@/api/generated/schema'
import {BUDGET_INTERVAL_ORDER} from '@/components/finance/budgets'
import type {BudgetDraft} from './budgetDraft'

/**
 * How a budget runs: once from its start to a use-by date, after which the rest lapses, or again
 * every interval from its start until an end that may be left open.
 */
const draft = defineModel<BudgetDraft>({required: true})

const {t} = useI18n()

const kind = computed({
  get: () => draft.value.kind,
  set: (value: string) => { draft.value = {...draft.value, kind: value === 'REPEAT' ? 'REPEAT' : 'ONCE'} },
})

const startsOn = computed({
  get: () => draft.value.startsOn,
  set: (value: string | undefined) => { draft.value = {...draft.value, startsOn: value ?? ''} },
})

const endsOn = computed({
  get: () => draft.value.endsOn,
  set: (value: string | undefined) => { draft.value = {...draft.value, endsOn: value ?? ''} },
})

const interval = computed({
  get: () => draft.value.interval,
  set: (value: string | number | null | undefined) => {
    draft.value = {...draft.value, interval: BUDGET_INTERVAL_ORDER.find(option => option === value) ?? BudgetInterval.YEARLY}
  },
})
</script>

<template>
  <div class="space-y-4">
    <ToggleSwitch v-model="kind" option-a="ONCE" option-b="REPEAT" :label-a="t('finance.budgets.once')" :label-b="t('finance.budgets.repeating')"
                  data-testid="finance-budget-kind"/>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.budgets.startsOn')">
        <DateInput v-model="startsOn" data-testid="finance-budget-starts"/>
      </LabelledField>
      <LabelledField v-if="draft.kind === 'REPEAT'" :label="t('finance.budgets.intervalLabel')" :help="t('finance.budgets.intervalHelp')">
        <SelectInput v-model="interval" data-testid="finance-budget-interval">
          <option v-for="option in BUDGET_INTERVAL_ORDER" :key="option" :value="option">{{ t(`finance.budgets.intervalName.${option}`) }}</option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="draft.kind === 'ONCE' ? t('finance.budgets.useBy') : t('finance.budgets.endsOn')"
                     :help="draft.kind === 'ONCE' ? t('finance.budgets.useByHelp') : t('finance.budgets.endsOnHelp')" :hint="draft.kind === 'REPEAT'">
        <DateInput v-model="endsOn" data-testid="finance-budget-ends"/>
      </LabelledField>
    </div>
  </div>
</template>
