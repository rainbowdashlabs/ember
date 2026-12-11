/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {providePublicCatalogSource} from '~/composables/useCatalogSource'
import PublicRentalCatalogView from '~/views/public/PublicRentalCatalogView.vue'

definePageMeta({
  layout: 'public-station',
  name: 'public-station-rental',
})

providePublicCatalogSource()
</script>

<template>
  <PublicRentalCatalogView />
</template>
