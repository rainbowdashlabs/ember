/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {PriceCover} from '@/api/generated/schema'
import {coverText} from './linePrice'

/**
 * The combination of a row's prices a loan of one piece is priced at for its days, such as "Berechnet als 1 Woche,
 * 2 Tage". Nothing shows without one.
 */
const props = defineProps<{
  cover?: PriceCover | null
}>()

const {t} = useI18n()

const parts = computed(() => coverText(props.cover, (unit, count) => count === 1
  ? t(`lendingOffer.coverOne.${unit}`)
  : t(`lendingOffer.coverMany.${unit}`, {count})))
</script>

<template>
  <MutedText v-if="parts" tag="p" data-testid="lending-price-cover">{{ t('lendingOffer.cover', {parts}) }}</MutedText>
</template>
