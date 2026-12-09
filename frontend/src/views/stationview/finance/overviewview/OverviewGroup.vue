/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import SectionHeader from '@/components/typography/SectionHeader.vue'

/**
 * One of the two groups of the overview, "Für mich" and the organisation: a heading above the sections it holds.
 */
defineProps<{
  title: string
}>()
</script>

<template>
  <section class="space-y-4">
    <SectionHeader>{{ title }}</SectionHeader>
    <slot/>
  </section>
</template>
