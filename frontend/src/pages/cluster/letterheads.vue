/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LetterEdgesView from '~/views/stationview/documents/LetterEdgesView.vue'
import {ASSOCIATION_TEMPLATE_SCREENS} from '~/views/stationview/documents/templateScreens'

definePageMeta({
  layout: 'cluster',
  name: 'cluster-document-letter-edges',
})
</script>

<template>
  <LetterEdgesView :screens="ASSOCIATION_TEMPLATE_SCREENS" />
</template>
