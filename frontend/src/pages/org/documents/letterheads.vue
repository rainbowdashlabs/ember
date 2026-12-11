/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LetterEdgesView from '~/views/stationview/documents/LetterEdgesView.vue'
import {STATION_TEMPLATE_SCREENS} from '~/views/stationview/documents/templateScreens'

definePageMeta({
  layout: 'station',
  name: 'documents-letter-edges',
})
</script>

<template>
  <LetterEdgesView :screens="STATION_TEMPLATE_SCREENS" />
</template>
