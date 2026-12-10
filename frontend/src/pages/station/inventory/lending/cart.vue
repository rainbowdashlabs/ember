/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {provideCatalogSource} from '~/composables/useCatalogSource'
import LendingCartView from '~/views/stationview/inventory/LendingCartView.vue'

definePageMeta({
  layout: 'station',
  name: 'inventory-lending-cart',
})

provideCatalogSource('partners')
</script>

<template>
  <LendingCartView />
</template>
