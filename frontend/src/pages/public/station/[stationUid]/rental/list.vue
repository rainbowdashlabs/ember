/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {providePublicCatalogSource} from '~/composables/useCatalogSource'
import PublicRentalListView from '~/views/public/PublicRentalListView.vue'

definePageMeta({
  layout: 'public-station',
  name: 'public-station-rental-list',
})

providePublicCatalogSource()
</script>

<template>
  <PublicRentalListView />
</template>
