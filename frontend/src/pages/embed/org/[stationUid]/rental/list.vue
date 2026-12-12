/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {socialMeta} from '~/util/socialMeta'
import {provideEmbedCatalogSource} from '~/composables/useCatalogSource'
import PublicRentalListView from '~/views/public/PublicRentalListView.vue'

definePageMeta({
  layout: 'embed',
  name: 'embed-station-rental-list',
})

provideEmbedCatalogSource()

const {t} = useI18n()

useHead({
  title: t('publicRental.listTitle'),
  meta: socialMeta({
    title: t('publicRental.listTitle'),
    description: t('publicRental.listSubtitle'),
  }),
})
</script>

<template>
  <PublicRentalListView />
</template>
