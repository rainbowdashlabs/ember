/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {socialMeta} from '~/util/socialMeta'
import {provideEmbedCatalogSource} from '~/composables/useCatalogSource'
import PublicRentalCatalogView from '~/views/public/PublicRentalCatalogView.vue'

definePageMeta({
  layout: 'embed',
  name: 'embed-station-rental',
})

provideEmbedCatalogSource()

const {t} = useI18n()

useHead({
  title: t('publicRental.title'),
  meta: socialMeta({
    title: t('publicRental.title'),
    description: t('publicRental.subtitle'),
  }),
})
</script>

<template>
  <PublicRentalCatalogView />
</template>
