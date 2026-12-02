/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import type {LabelPlace} from '@/api/generated/schema'
import LabelMarkerBadge from './LabelMarkerBadge.vue'
import {positionStyle} from '@/components/quiz/labelGeometry'

/**
 * The numbered markers of the places over a picture, for looking at only. Each place is numbered by
 * its position in the list, starting at one.
 */
defineProps<{
  places: LabelPlace[]
}>()
</script>

<template>
  <div class="pointer-events-none absolute inset-0" aria-hidden="true">
    <span v-for="(place, index) in places" :key="place.id" :style="positionStyle(place)" class="absolute -translate-x-1/2 -translate-y-1/2">
      <LabelMarkerBadge :number="index + 1"/>
    </span>
  </div>
</template>
