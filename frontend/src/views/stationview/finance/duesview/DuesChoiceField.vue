/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LabelledField from '@/components/input/LabelledField.vue'
import RadioInput from '@/components/input/toggle/RadioInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'

/** A choice between a few settings of a standing fee, each with its label, side by side where there is room. */
const choice = defineModel<string>({required: true})
defineProps<{
  label: string
  help?: string
  options: readonly {value: string; label: string}[]
  disabled?: boolean
  testId: string
}>()
</script>

<template>
  <LabelledField help-as-hint :label="label" :help="help" hint>
    <div class="flex flex-wrap gap-x-4 gap-y-1" :data-testid="testId">
      <FieldLabel v-for="option in options" :key="option.value" inline class="cursor-pointer">
        <RadioInput v-model="choice" :value="option.value" :disabled="disabled" :data-testid="`${testId}-${option.value}`"/>
        {{ option.label }}
      </FieldLabel>
    </div>
  </LabelledField>
</template>
