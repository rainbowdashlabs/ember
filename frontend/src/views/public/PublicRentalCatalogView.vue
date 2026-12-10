/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {titleWithStation} from '@/util/socialMeta'
import CatalogSection from '@/views/stationview/inventory/lendingcatalogview/CatalogSection.vue'

/** What a station rents out to the public, searchable and by days, read without signing in. */
const {t} = useI18n()
const source = useCatalogSource()
const {station} = usePublicStationAddress()

useHead(computed(() => ({title: titleWithStation(t(source.value.labels.title), station.value?.name)})))
</script>

<template>
  <ViewContent :title="t(source.labels.title)" :subtitle="t(source.labels.subtitle)">
    <CatalogSection/>
  </ViewContent>
</template>
