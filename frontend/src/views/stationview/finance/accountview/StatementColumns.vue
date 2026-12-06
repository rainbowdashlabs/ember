/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import type {FinanceCsvMapping} from '@/api/generated/schema'
import {MAPPING_FIELDS, REQUIRED_MAPPING_FIELDS, type MappingField} from '@/components/finance/statements'

/**
 * Which column of a CSV file holds what, picked from the file's headings: the day and the amount always, the
 * direction, purpose, name, IBAN and reference where the file has them, and how the day is written where the
 * usual forms do not fit.
 */
const mapping = defineModel<FinanceCsvMapping>({required: true})

defineProps<{
  /** The headings found in the file. */
  headings: readonly string[]
}>()

const {t} = useI18n()

function columnOf(field: MappingField): string {
  return mapping.value[field] ?? ''
}

function setColumn(field: MappingField, value: string | number | null | undefined) {
  mapping.value = {...mapping.value, [field]: typeof value === 'string' && value !== '' ? value : undefined}
}

function setPattern(value: string | undefined) {
  const pattern = value?.trim() ?? ''
  mapping.value = {...mapping.value, datePattern: pattern === '' ? undefined : pattern}
}
</script>

<template>
  <div class="grid gap-3 sm:grid-cols-2" data-testid="finance-statement-columns">
    <LabelledField v-for="field in MAPPING_FIELDS" :key="field" :label="t(`finance.statements.column.${field}`)"
                   :hint="!REQUIRED_MAPPING_FIELDS.includes(field)">
      <SelectInput :model-value="columnOf(field)" :data-testid="`finance-statement-column-${field}`"
                   @update:model-value="value => setColumn(field, value)">
        <option value="">{{ t('finance.statements.noColumn') }}</option>
        <option v-for="heading in headings" :key="heading" :value="heading">{{ heading }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField help-as-hint :label="t('finance.statements.datePattern')" :help="t('finance.statements.datePatternHelp')" hint>
      <TextInput :model-value="mapping.datePattern ?? ''" autocomplete="off" data-testid="finance-statement-date-pattern"
                 @update:model-value="setPattern"/>
    </LabelledField>
  </div>
</template>
