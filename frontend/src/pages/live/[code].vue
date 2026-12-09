/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LiveQuizJoinView from '~/views/public/LiveQuizJoinView.vue'

definePageMeta({
  name: 'shared-live-quiz',
  public: true,
  layout: false,
})
</script>

<template>
  <LiveQuizJoinView />
</template>
