/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {CatalogTerms} from '@/api/generated/schema'
import LinePriceTag from './LinePriceTag.vue'

/**
 * What borrowing a row costs and how many one request may ask for, as the station's terms set them. Nothing shows
 * for a row without terms.
 */
defineProps<{
  terms?: CatalogTerms
}>()
</script>

<template>
  <LinePriceTag :price="terms?.price" :max-per-request="terms?.maxPerRequest" :longest-days="terms?.longestDays"/>
</template>
