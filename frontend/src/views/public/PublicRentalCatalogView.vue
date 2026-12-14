/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {usePublicSectionTitle} from '@/composables/usePublicSectionTitle'
import {PublicSection} from '@/api/generated/schema'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {socialMeta, stationLogoImage, titleWithStation, useAbsoluteUrl} from '@/util/socialMeta'
import CatalogSection from '@/views/stationview/inventory/lendingcatalogview/CatalogSection.vue'

/** What a station rents out to the public, searchable and by days, read without signing in. */
const {t} = useI18n()
const ownTitle = usePublicSectionTitle(PublicSection.RENTAL)
const source = useCatalogSource()
const {station} = usePublicStationAddress()
const absoluteUrl = useAbsoluteUrl()
const headTitle = computed(() => titleWithStation(ownTitle.value ?? t(source.value.labels.title), station.value?.name))

useHead(computed(() => {
  const info = station.value
  return {
    title: headTitle.value,
    meta: info
        ? socialMeta({
          title: headTitle.value,
          description: t('publicStation.meta.rental', {station: info.name}),
          imageUrl: absoluteUrl(stationLogoImage(info)),
        })
        : [],
  }
}))
</script>

<template>
  <ViewContent :title="ownTitle ?? t(source.labels.title)" :subtitle="t(source.labels.subtitle)">
    <CatalogSection/>
  </ViewContent>
</template>
