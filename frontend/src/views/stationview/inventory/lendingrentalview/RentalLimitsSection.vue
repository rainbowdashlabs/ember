/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import DecimalInput from '@/components/input/number/DecimalInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'

/**
 * How far ahead and for how long guests may rent, how many of a thing one request may ask for where the offer
 * sets no maximum, the most deposit one request asks, and how long the station keeps a guest's data after their last
 * rental.
 */
const noticeDays = defineModel<number>('noticeDays', {required: true})
const longestDays = defineModel<number>('longestDays', {required: true})
const horizonMonths = defineModel<number>('horizonMonths', {required: true})
const defaultMaxPerRequest = defineModel<number>('defaultMaxPerRequest', {required: true})
const guestRetentionDays = defineModel<number | null>('guestRetentionDays', {required: true})
/** The most deposit one request asks, in euros; empty for no cap. */
const depositCap = defineModel<number | undefined>('depositCap', {required: true})

const props = defineProps<{
  /** The most days the instance keeps a guest, which the station may only shorten. */
  longestRetentionDays: number
}>()

const {t} = useI18n()

const retentionError = computed(() => {
  const days = guestRetentionDays.value
  if (days == null || (days >= 1 && days <= props.longestRetentionDays)) return ''
  return t('lendingRental.retentionDaysOutside', {max: props.longestRetentionDays})
})

const retention = computed({
  get: () => guestRetentionDays.value ?? undefined,
  set: (days: number | undefined) => { guestRetentionDays.value = days == null || Number.isNaN(days) ? null : days },
})
</script>

<template>
  <NeutralContainer class="space-y-4">
    <SubHeader>{{ t('lendingRental.limitsTitle') }}</SubHeader>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
      <LabelledField :label="t('lendingRental.noticeDays')" :help="t('lendingRental.noticeDaysHelp')">
        <NumberInput v-model="noticeDays" data-testid="rental-notice"/>
      </LabelledField>
      <LabelledField :label="t('lendingRental.longestDays')" :help="t('lendingRental.longestDaysHelp')">
        <NumberInput v-model="longestDays" data-testid="rental-longest"/>
      </LabelledField>
      <LabelledField :label="t('lendingRental.horizonMonths')" :help="t('lendingRental.horizonMonthsHelp')">
        <NumberInput v-model="horizonMonths" data-testid="rental-horizon"/>
      </LabelledField>
      <LabelledField :label="t('lendingRental.defaultMax')" :help="t('lendingRental.defaultMaxHelp')">
        <NumberInput v-model="defaultMaxPerRequest" data-testid="rental-default-max"/>
      </LabelledField>
      <LabelledField :label="t('lendingRental.depositCap')" :help="t('lendingRental.depositCapHelp')">
        <DecimalInput v-model="depositCap" :placeholder="t('lendingRental.depositCapPlaceholder')" data-testid="rental-deposit-cap"/>
      </LabelledField>
      <LabelledField :label="t('lendingRental.retentionDays')" :help="t('lendingRental.retentionDaysHelp', {max: longestRetentionDays})"
                     :error="retentionError" hint>
        <NumberInput v-model="retention" :placeholder="t('lendingRental.retentionDaysPlaceholder', {max: longestRetentionDays})"
                     data-testid="rental-retention"/>
      </LabelledField>
    </div>
  </NeutralContainer>
</template>
