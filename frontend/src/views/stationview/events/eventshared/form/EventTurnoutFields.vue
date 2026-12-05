/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import NumberInput from '@/components/input/number/NumberInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * How many sign-ups an appointment needs and how many days ahead that is checked. The appointment form
 * and the creation wizard both mount these fields.
 */
const minRegistrations = defineModel<number>('minRegistrations')
const thresholdDays = defineModel<number>('thresholdDays')

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('events.minRegistrations') }}</FieldLabel>
    <NumberInput v-model="minRegistrations" placeholder="" data-testid="event-min-registrations"/>
  </div>

  <div v-if="minRegistrations && minRegistrations > 0" class="space-y-1">
    <div class="flex items-center gap-1">
      <FieldLabel>{{ t('events.thresholdDays') }}</FieldLabel>
      <HintIcon :text="t('events.thresholdDaysHint')"/>
    </div>
    <NumberInput v-model="thresholdDays" :placeholder="t('events.thresholdDaysPlaceholder')"/>
  </div>
</template>
