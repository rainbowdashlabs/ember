/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {CatalogTerms} from '@/api/generated/schema'
import {formatCents} from '@/util/price'

/**
 * What borrowing a row costs and how many one request may ask for, as the station's terms set them. Nothing shows
 * for a row without terms.
 */
const props = defineProps<{
  terms?: CatalogTerms
}>()

const {t} = useI18n()

const price = computed(() => props.terms?.priceCents != null && props.terms.priceUnit
  ? `${formatCents(props.terms.priceCents)} ${t(`lendingOffer.unit.${props.terms.priceUnit}`)}`
  : '')
const limit = computed(() => props.terms?.maxPerRequest != null
  ? t('lendingOffer.terms.maxShort', {count: props.terms.maxPerRequest})
  : '')
const note = computed(() => props.terms?.priceNote ?? '')
const remarks = computed(() => [limit.value, note.value].filter(Boolean).join(' · '))
</script>

<template>
  <p v-if="price || remarks" class="flex flex-wrap gap-x-2 text-sm" data-testid="lending-price">
    <span v-if="price" class="font-medium">{{ price }}</span>
    <MutedText v-if="remarks">{{ remarks }}</MutedText>
  </p>
</template>
