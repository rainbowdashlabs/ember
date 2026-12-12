/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {ProductDetail} from '@/api/generated/schema'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {plainTextExcerpt, socialMeta, stationLogoImage, titleWithStation, useAbsoluteUrl} from '@/util/socialMeta'
import LendingProductView from '@/views/stationview/inventory/LendingProductView.vue'

/** One product a station rents out, read without signing in, named in the head so a shared link shows it. */
const {t} = useI18n()
const {station} = usePublicStationAddress()
const absoluteUrl = useAbsoluteUrl()
const product = ref<ProductDetail | null>(null)

const headTitle = computed(() => titleWithStation(product.value?.product.name ?? t('publicRental.title'), station.value?.name))

useHead(computed(() => {
  const info = station.value
  return {
    title: headTitle.value,
    meta: info
        ? socialMeta({
          title: headTitle.value,
          description: plainTextExcerpt(product.value?.product.description ?? '') || t('publicStation.meta.rental', {station: info.name}),
          imageUrl: absoluteUrl(stationLogoImage(info)),
        })
        : [],
  }
}))
</script>

<template>
  <LendingProductView @loaded="product = $event"/>
</template>
