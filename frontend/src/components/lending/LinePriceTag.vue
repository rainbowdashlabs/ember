/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {LinePrice, PriceCover} from '@/api/generated/schema'
import CoverLine from './CoverLine.vue'
import {priceText} from './linePrice'
import {formatCents} from '@/util/price'

/**
 * What borrowing a row or a loan line costs: every price that is set with its note, how many one request may ask for,
 * how long a loan lasts at most and the deposit one piece asks where those are known, and where the days are known,
 * the combination of the prices the loan is priced at. Nothing shows without any of them.
 */
const props = defineProps<{
  price?: LinePrice | null
  maxPerRequest?: number | null
  longestDays?: number | null
  /** The deposit one piece asks, in cents. */
  depositCents?: number | null
  /** The cheapest combination of the prices for the days asked for, where they are known. */
  cover?: PriceCover | null
}>()

const {t} = useI18n()

const text = computed(() => priceText(props.price, unit => t(`lendingOffer.unit.${unit}`)))
const remarks = computed(() => [
  props.maxPerRequest != null ? t('lendingOffer.terms.maxShort', {count: props.maxPerRequest}) : '',
  props.longestDays != null ? t('lendingOffer.terms.longestShort', {count: props.longestDays}) : '',
  props.depositCents != null ? t('lendingOffer.terms.depositShort', {amount: formatCents(props.depositCents)}) : '',
  props.price?.note ?? '',
].filter(Boolean).join(' · '))
</script>

<template>
  <div v-if="text || remarks || cover?.parts.length" class="text-sm" data-testid="lending-price">
    <p v-if="text || remarks" class="flex flex-wrap gap-x-2">
      <span v-if="text" class="font-medium">{{ text }}</span>
      <MutedText v-if="remarks">{{ remarks }}</MutedText>
    </p>
    <CoverLine :cover="cover"/>
  </div>
</template>
