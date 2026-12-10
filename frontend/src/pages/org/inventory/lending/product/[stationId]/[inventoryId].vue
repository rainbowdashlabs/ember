/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {provideCatalogSource} from '~/composables/useCatalogSource'
import LendingProductView from '~/views/stationview/inventory/LendingProductView.vue'

definePageMeta({
  layout: 'station',
  name: 'inventory-lending-product',
})

provideCatalogSource('partners')
</script>

<template>
  <LendingProductView />
</template>
