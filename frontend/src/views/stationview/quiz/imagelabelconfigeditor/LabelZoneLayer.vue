/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import type {LabelPlace, LabelZone} from '@/api/generated/schema'

/**
 * The zones of the places, drawn as half transparent ellipses over the picture. The drawing is
 * stretched to the picture's box, so a zone given as fractions of the width and height lands where it
 * belongs at any size. A zone still being drawn is shown dashed.
 */
defineProps<{
  places: LabelPlace[]
  selectedId?: string | null
  drawing?: LabelZone | null
}>()
</script>

<template>
  <svg class="pointer-events-none absolute inset-0 h-full w-full" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
    <template v-for="place in places" :key="place.id">
      <ellipse
          v-if="place.zone"
          :cx="place.zone.x * 100"
          :cy="place.zone.y * 100"
          :rx="place.zone.rx * 100"
          :ry="place.zone.ry * 100"
          :class="place.id === selectedId ? 'fill-secondary/35 stroke-secondary-accent' : 'fill-primary/25 stroke-primary'"
          stroke-width="2"
          vector-effect="non-scaling-stroke"
      />
    </template>
    <ellipse
        v-if="drawing"
        :cx="drawing.x * 100"
        :cy="drawing.y * 100"
        :rx="drawing.rx * 100"
        :ry="drawing.ry * 100"
        class="fill-secondary/20 stroke-secondary-accent"
        stroke-width="2"
        stroke-dasharray="6 4"
        vector-effect="non-scaling-stroke"
    />
  </svg>
</template>
