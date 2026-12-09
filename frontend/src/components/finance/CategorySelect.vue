/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import type {CategoryChoice} from './categories'

/**
 * The category something is booked on, picked among the choices a form offers. The empty entry asks for a category;
 * it can be picked only where the form allows none.
 */
const categoryId = defineModel<number | null>({required: true})

const props = withDefaults(defineProps<{
  choices: readonly CategoryChoice[]
  /** The translation key of the label. */
  labelKey?: string
  /** A line on what the choice means, shown behind a hint beside the label. */
  help?: string
  testId: string
  disabled?: boolean
  /** Whether the empty entry can be picked, leaving the category open. */
  allowNone?: boolean
}>(), {labelKey: 'finance.bookings.category', help: undefined, disabled: false, allowNone: false})

const {t} = useI18n()

const value = computed({
  get: () => categoryId.value,
  set: (next: string | number | null | undefined) => { categoryId.value = next === null || next === undefined || next === '' ? null : Number(next) },
})
</script>

<template>
  <LabelledField :label="t(labelKey)" :help="help" :help-as-hint="help !== undefined">
    <SelectInput v-model="value" :disabled="props.disabled" :data-testid="testId">
      <option :value="null" :disabled="!allowNone">{{ t('finance.budgets.pickCategory') }}</option>
      <option v-for="choice in choices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
    </SelectInput>
  </LabelledField>
</template>
