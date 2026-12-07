/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LetterPageDefaultsView from '~/views/stationview/documents/LetterPageDefaultsView.vue'
import {ASSOCIATION_TEMPLATE_SCREENS} from '~/views/stationview/documents/templateScreens'

definePageMeta({
  layout: 'cluster',
  name: 'cluster-document-page-defaults',
})
</script>

<template>
  <LetterPageDefaultsView :screens="ASSOCIATION_TEMPLATE_SCREENS" />
</template>
