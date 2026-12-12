/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {daysOf} from '@/components/finance/duesFees'
import {monthName} from '@/util/format'

/**
 * A day of the year without its year, as a standing fee's request and due dates are set: the day, then the month.
 * Only days every year has are offered, so February ends on the 28th; a day the new month lacks moves to its last.
 */
const month = defineModel<number>('month', {required: true})
const day = defineModel<number>('day', {required: true})
defineProps<{
  label: string
  testId: string
}>()

const MONTHS: readonly number[] = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12]
const days = computed(() => Array.from({length: daysOf(month.value)}, (_, index) => index + 1))

function setMonth(value: string | number | null | undefined) {
  month.value = Number(value)
  day.value = Math.min(day.value, daysOf(month.value))
}
</script>

<template>
  <LabelledField :label="label">
    <div class="flex gap-2">
      <SelectInput :model-value="day" class="w-20" :data-testid="`${testId}-day`" @update:model-value="value => day = Number(value)">
        <option v-for="each in days" :key="each" :value="each">{{ each }}.</option>
      </SelectInput>
      <SelectInput :model-value="month" class="min-w-0 flex-1" :data-testid="`${testId}-month`" @update:model-value="setMonth">
        <option v-for="each in MONTHS" :key="each" :value="each">{{ monthName(each) }}</option>
      </SelectInput>
    </div>
  </LabelledField>
</template>
