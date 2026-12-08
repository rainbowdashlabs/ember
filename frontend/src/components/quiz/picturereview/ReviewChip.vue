/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import AppIcon from '@/components/display/AppIcon.vue'
import {centredStyle, type LabelPoint} from '@/components/quiz/labelGeometry'
import {chipStyle} from '../questioncard/questioninputcard/imagelabelinput/imageLabel'

/**
 * A term the learner put on the picture, beside its marker or its pin, in green when it is right and in
 * red when it is wrong. With `pin` a dot marks the exact point the term was put at. It is only looked at:
 * the list beside the picture carries the same in words.
 */
defineProps<{
  text: string
  point: LabelPoint
  correct: boolean
  pin?: boolean
  /** The other points on the picture, which limit how wide the chip may get. */
  neighbours?: LabelPoint[]
}>()
</script>

<template>
  <span
    v-if="pin"
    class="absolute z-10 h-3 w-3 rounded-full border-2 border-white shadow"
    :class="correct ? 'bg-success' : 'bg-error'"
    :style="centredStyle(point)"
  />
  <span
    :style="chipStyle(point, neighbours)"
    class="absolute z-20 flex items-center gap-1 rounded border bg-bg-light px-2 py-0.5 text-xs text-(--text) shadow dark:bg-bg-dark"
    :class="correct ? 'border-success' : 'border-error'"
  >
    <AppIcon :icon="['fas', correct ? 'check' : 'xmark']" :class="correct ? 'text-success' : 'text-error'"/>
    <span class="line-clamp-2 break-words">{{ text }}</span>
  </span>
</template>
