/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import DecimalInput from '@/components/input/number/DecimalInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import ChoiceCards from '@/components/input/ChoiceCards.vue'
import type {PriceUnit} from '@/api/generated/schema'
import {unitsOf, type Pricing, type TermsDraft} from './termsDraft'

/**
 * The fields of a row's terms: how the row is priced, by its length or flat, with a price per day, weekend and week
 * for the first and one price for the whole loan for the second, any of them empty, and unless only the prices are
 * asked for, a note, the maximum per request, the longest a loan may last and the deposit one piece asks.
 */
const draft = defineModel<TermsDraft>({required: true})
defineProps<{
  /** Whether only the prices are asked for, as when several rows get one price. */
  onlyPrice?: boolean
  disabled?: boolean
}>()

const {t} = useI18n()
const fieldId = useId()
const noteId = useId()
const maxId = useId()
const longestId = useId()
const depositId = useId()

const units = computed(() => unitsOf(draft.value.pricing))
const pricings = computed(() => (['LENGTH', 'FLAT'] as const).map(value => ({
  value, label: t(`lendingOffer.terms.pricing.${value}`), hint: t(`lendingOffer.terms.pricing.${value}Hint`), testId: `lending-terms-pricing-${value}`,
})))

const pricing = computed({
  get: (): Pricing | null => draft.value.pricing,
  set: (value: Pricing | null) => {
    if (value) draft.value = {...draft.value, pricing: value}
  },
})

const maxPerRequest = computed(() => draft.value.maxPerRequest as number | undefined)
const longestDays = computed(() => draft.value.longestDays as number | undefined)
const deposit = computed(() => draft.value.deposit as number | undefined)

function eurosIn(unit: PriceUnit): number | undefined {
  return draft.value.euros[unit] as number | undefined
}

function setPrice(unit: PriceUnit, value: number | undefined) {
  draft.value = {...draft.value, euros: {...draft.value.euros, [unit]: value}}
}

function set<K extends keyof TermsDraft>(key: K, value: TermsDraft[K]) {
  draft.value = {...draft.value, [key]: value}
}
</script>

<template>
  <div class="space-y-3" data-testid="lending-terms-fields">
    <ChoiceCards v-model="pricing" :options="pricings" :label="t('lendingOffer.terms.pricing.label')"/>
    <div class="grid grid-cols-1 gap-3 sm:grid-cols-3">
      <div v-for="unit in units" :key="unit" class="space-y-1">
        <FieldLabel :for="`${fieldId}-${unit}`">{{ t(`lendingOffer.terms.priceIn.${unit}`) }}</FieldLabel>
        <DecimalInput :id="`${fieldId}-${unit}`" :model-value="eurosIn(unit)" :disabled="disabled"
                      :data-testid="`lending-terms-price-${unit}`" @update:model-value="value => setPrice(unit, value)"/>
      </div>
    </div>
    <div v-if="!onlyPrice" class="grid grid-cols-1 gap-3 sm:grid-cols-3">
      <div class="space-y-1">
        <FieldLabel :for="noteId">{{ t('lendingOffer.terms.note') }}</FieldLabel>
        <TextInput :id="noteId" :model-value="draft.note" :placeholder="t('lendingOffer.terms.notePlaceholder')" :disabled="disabled"
                   data-testid="lending-terms-note" @update:model-value="value => set('note', value ?? '')"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="maxId">{{ t('lendingOffer.terms.maxPerRequest') }}</FieldLabel>
        <NumberInput :id="maxId" :model-value="maxPerRequest" :disabled="disabled" data-testid="lending-terms-max"
                     @update:model-value="value => set('maxPerRequest', value)"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="longestId">{{ t('lendingOffer.terms.longestDays') }}</FieldLabel>
        <NumberInput :id="longestId" :model-value="longestDays" :placeholder="t('lendingOffer.terms.longestDaysPlaceholder')"
                     :disabled="disabled" data-testid="lending-terms-longest" @update:model-value="value => set('longestDays', value)"/>
      </div>
    </div>
    <div v-if="!onlyPrice" class="grid grid-cols-1 gap-3 sm:grid-cols-3">
      <div class="space-y-1">
        <FieldLabel :for="depositId">{{ t('lendingOffer.terms.deposit') }}</FieldLabel>
        <DecimalInput :id="depositId" :model-value="deposit" :disabled="disabled" data-testid="lending-terms-deposit"
                      @update:model-value="value => set('deposit', value)"/>
      </div>
    </div>
  </div>
</template>
