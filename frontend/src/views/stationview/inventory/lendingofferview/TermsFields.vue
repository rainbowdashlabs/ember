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
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import {PriceUnit} from '@/api/generated/schema'
import type {TermsDraft} from './termsDraft'

/** The fields of a row's terms: price and unit, and unless only the price is set, a note and the maximum per request. */
const draft = defineModel<TermsDraft>({required: true})
defineProps<{
  /** Whether only price and unit are asked for, as when several rows get one price. */
  onlyPrice?: boolean
  disabled?: boolean
}>()

const {t} = useI18n()
const priceId = useId()
const unitId = useId()
const noteId = useId()
const maxId = useId()
const UNITS = [PriceUnit.PER_RENTAL, PriceUnit.PER_DAY, PriceUnit.PER_WEEKEND, PriceUnit.PER_WEEK] as const

const euros = computed(() => draft.value.euros as number | undefined)
const maxPerRequest = computed(() => draft.value.maxPerRequest as number | undefined)

function set<K extends keyof TermsDraft>(key: K, value: TermsDraft[K]) {
  draft.value = {...draft.value, [key]: value}
}
</script>

<template>
  <div class="grid grid-cols-1 gap-3 sm:grid-cols-2" data-testid="lending-terms-fields">
    <div class="space-y-1">
      <FieldLabel :for="priceId">{{ t('lendingOffer.terms.price') }}</FieldLabel>
      <DecimalInput :id="priceId" :model-value="euros" :disabled="disabled" data-testid="lending-terms-price"
                    @update:model-value="value => set('euros', value)"/>
    </div>
    <div class="space-y-1">
      <FieldLabel :for="unitId">{{ t('lendingOffer.terms.unit') }}</FieldLabel>
      <SelectInput :id="unitId" :model-value="draft.unit" class="w-full" :disabled="disabled" data-testid="lending-terms-unit"
                   @update:model-value="value => set('unit', value as TermsDraft['unit'])">
        <option value="">{{ t('lendingOffer.terms.noUnit') }}</option>
        <option v-for="unit in UNITS" :key="unit" :value="unit">{{ t(`lendingOffer.unit.${unit}`) }}</option>
      </SelectInput>
    </div>
    <template v-if="!onlyPrice">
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
    </template>
  </div>
</template>
