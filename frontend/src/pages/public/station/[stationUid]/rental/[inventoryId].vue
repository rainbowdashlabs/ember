/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {providePublicCatalogSource} from '~/composables/useCatalogSource'
import LendingProductView from '~/views/stationview/inventory/LendingProductView.vue'

definePageMeta({
  layout: 'public-station',
  name: 'public-station-rental-product',
})

providePublicCatalogSource()
</script>

<template>
  <LendingProductView />
</template>
