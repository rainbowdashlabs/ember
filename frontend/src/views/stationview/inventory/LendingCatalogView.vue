/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {useSession} from '@/composables/useSession'
import CatalogSection from './lendingcatalogview/CatalogSection.vue'

/** The lending catalog: the gear of its source as products, by days, search and station. */
const {t} = useI18n()
const {loaded} = useSession()
const source = useCatalogSource()
</script>

<template>
  <ViewContent :title="t(source.labels.title)" :subtitle="t(source.labels.subtitle)">
    <CatalogSection v-if="loaded"/>
  </ViewContent>
</template>
