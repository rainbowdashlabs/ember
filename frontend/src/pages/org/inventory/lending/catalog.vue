/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {provideCatalogSource} from '~/composables/useCatalogSource'
import LendingCatalogView from '~/views/stationview/inventory/LendingCatalogView.vue'

definePageMeta({
  layout: 'station',
  name: 'inventory-lending-catalog',
})

provideCatalogSource('partners')
</script>

<template>
  <LendingCatalogView />
</template>
