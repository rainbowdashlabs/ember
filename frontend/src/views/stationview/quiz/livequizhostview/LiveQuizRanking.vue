/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { LiveQuizStanding } from '@/api/generated/schema'

/** The ranking of a live quiz: place, name, points and what the last question added. */
defineProps<{
  standings: LiveQuizStanding[]
}>()

const { t } = useI18n()
</script>

<template>
  <ol class="flex flex-col gap-2" data-testid="live-ranking">
    <li v-for="standing in standings" :key="standing.memberId"
        class="flex items-center gap-4 rounded-lg px-4 py-2 bg-bg-light-accent dark:bg-bg-dark-accent text-2xl"
        data-testid="live-ranking-row">
      <span class="w-10 text-right font-bold tabular-nums">{{ standing.place }}.</span>
      <span class="flex-1 font-medium">{{ standing.name }}</span>
      <span v-if="standing.gained > 0" class="text-success text-xl tabular-nums">+{{ standing.gained }}</span>
      <span class="tabular-nums font-semibold">{{ t('quiz.live.points', { points: standing.total }) }}</span>
    </li>
  </ol>
</template>
