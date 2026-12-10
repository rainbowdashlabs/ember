/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, onUnmounted, provide} from 'vue'
import {useRoute} from 'vue-router'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PageHeader from '@/components/typography/PageHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {PublicStationInfo} from '@/api/generated/schema'
import {usePublicFailure} from '@/composables/usePublicFailure'
import {usePageHeader} from '@/composables/usePageHeader'
import {useTheme} from '@/composables/useTheme'
import {apiUrl} from '@/util/apiUrl'
import {browserEmbedFrame, reportEmbedHeight} from '@/util/embedHeight'

/**
 * A station's page shown inside a frame on another site: the station's colours and the page itself, without the
 * sidebar, the header bar or any way out of the frame.
 *
 * <p>The station is read during the server render, as the public shell does, so the page arrives in its colours. The
 * frame sends its height to the site around it whenever that changes, so the frame grows with the page rather than
 * scrolling inside it.
 */
const route = useRoute()
const {title, subtitle} = usePageHeader()

const stationUid = computed(() => String(route.params.stationUid ?? ''))
const apiBase = apiUrl('')

const {data: station, error: loadError, status} = await useAsyncData(
    `embed-station-${route.params.stationUid}`,
    () => $fetch<PublicStationInfo>(`${apiBase}/public/station/${stationUid.value}/info`),
    {watch: [stationUid]},
)

const loading = computed(() => status.value === 'pending')
const failure = usePublicFailure(loadError, {
  message: 'publicStation.stationGone',
  guidance: 'publicStation.stationGoneGuidance',
})

provide('publicStation', computed(() => station.value ?? null))

let stopReporting: () => void = () => undefined

onMounted(() => {
  if (station.value) {
    useTheme().applyStationOverride(station.value.defaultTheme, station.value.defaultFeel, station.value.customThemeColors)
  }
  stopReporting = reportEmbedHeight(browserEmbedFrame())
})

onUnmounted(() => {
  stopReporting()
  useTheme().clearStationOverride()
})
</script>

<template>
  <main class="min-h-0 bg-(--bg) text-(--text)" data-testid="embed-shell">
    <Spinner v-if="loading" size="lg" class="mt-8"/>
    <FailureAlert v-else-if="failure" :failure="failure" class="m-4"/>
    <template v-else-if="station">
      <header v-if="title" class="px-4 pt-4 sm:px-6">
        <PageHeader>{{ title }}</PageHeader>
        <MutedText v-if="subtitle" tag="p">{{ subtitle }}</MutedText>
      </header>
      <slot/>
    </template>
  </main>
</template>
