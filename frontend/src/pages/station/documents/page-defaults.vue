/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LetterPageDefaultsView from '~/views/stationview/documents/LetterPageDefaultsView.vue'
import {STATION_TEMPLATE_SCREENS} from '~/views/stationview/documents/templateScreens'

definePageMeta({
  layout: 'station',
  name: 'documents-page-defaults',
})
</script>

<template>
  <LetterPageDefaultsView :screens="STATION_TEMPLATE_SCREENS" />
</template>
