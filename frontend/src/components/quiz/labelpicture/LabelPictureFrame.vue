/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import AuthImage from '@/components/display/AuthImage.vue'

/**
 * The picture of a question to label, with whatever is drawn over it in the slot.
 *
 * <p>The frame takes exactly the size the picture is drawn at, never letterboxed, so a layer placed with
 * `absolute inset-0` covers the picture and nothing else. That is what lets every position be a
 * fraction of the picture's width and height, whatever size it is shown at.
 *
 * <p>A picture picked but not yet uploaded comes as `localSrc`; one already stored comes as
 * `authSrc` and is fetched with the reader's session.
 */
defineProps<{
  localSrc?: string | null
  authSrc?: string | null
  alt: string
  /** The tallest the picture is drawn, as a Tailwind class. */
  maxHeightClass?: string
}>()
</script>

<template>
  <div class="relative inline-block max-w-full select-none align-top">
    <img v-if="localSrc" :src="localSrc" :alt="alt" draggable="false" :class="maxHeightClass ?? 'max-h-[70vh]'" class="block h-auto w-auto max-w-full rounded-theme"/>
    <AuthImage v-else-if="authSrc" :src="authSrc" :alt="alt" draggable="false" :class="maxHeightClass ?? 'max-h-[70vh]'" class="block h-auto w-auto max-w-full rounded-theme"/>
    <slot/>
  </div>
</template>
