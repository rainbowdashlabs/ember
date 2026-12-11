/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {socialMeta} from '~/util/socialMeta'
import {provideEmbedCatalogSource} from '~/composables/useCatalogSource'
import LendingProductView from '~/views/stationview/inventory/LendingProductView.vue'

definePageMeta({
  layout: 'embed',
  name: 'embed-station-rental-product',
})

provideEmbedCatalogSource()

const {t} = useI18n()

useHead({
  title: t('publicRental.productSubtitle'),
  meta: socialMeta({
    title: t('publicRental.productSubtitle'),
    description: t('publicRental.subtitle'),
  }),
})
</script>

<template>
  <LendingProductView />
</template>
