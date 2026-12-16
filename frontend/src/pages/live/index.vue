/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LiveQuizCodeView from '~/views/public/LiveQuizCodeView.vue'

definePageMeta({
  name: 'shared-live-quiz-code',
  public: true,
  layout: false,
})
</script>

<template>
  <LiveQuizCodeView />
</template>
