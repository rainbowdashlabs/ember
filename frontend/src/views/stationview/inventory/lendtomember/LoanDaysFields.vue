/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import DateInput from '@/components/input/datetime/DateInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {getLendingSettings} from '@/api/lendingTerms'
import {lastAllowedDay} from '@/components/lending/loanPeriod'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * The days a loan a manager enters runs, and what it is for. The last day cannot be picked later than the station's
 * longest period allows; an offer's own shorter period is held by the station when the loan is entered.
 */
const dateFrom = defineModel<string>('dateFrom', {required: true})
const dateTo = defineModel<string>('dateTo', {required: true})
const occasion = defineModel<string>('occasion', {required: true})

const {t} = useI18n()
const ids = {from: useId(), to: useId(), occasion: useId()}
const longestDays = ref<number | null>(null)

useAsyncLoader(async (isCurrent) => {
  const settings = await getLendingSettings()
  if (isCurrent()) longestDays.value = settings.longestDays
})

const lastDay = computed(() => lastAllowedDay(dateFrom.value, longestDays.value))
</script>

<template>
  <div class="space-y-4">
    <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
      <div class="space-y-1">
        <FieldLabel :for="ids.from">{{ t('lending.dateFrom') }}</FieldLabel>
        <DateInput :id="ids.from" v-model="dateFrom" data-testid="loan-draft-from"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="ids.to">{{ t('lending.dateTo') }}</FieldLabel>
        <DateInput :id="ids.to" v-model="dateTo" :min="dateFrom || undefined" :max="lastDay" data-testid="loan-draft-to"/>
      </div>
    </div>
    <MutedText v-if="longestDays" tag="p" data-testid="loan-draft-longest">{{ t('lendingCartPage.longestHint', {count: longestDays}) }}</MutedText>
    <div class="space-y-1">
      <FieldLabel :for="ids.occasion">{{ t('lendingCartPage.occasion') }}</FieldLabel>
      <TextInput :id="ids.occasion" v-model="occasion" :placeholder="t('lendingCartPage.occasionPlaceholder')" data-testid="loan-draft-occasion"/>
    </div>
  </div>
</template>
