/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import PageHeader from '@/components/typography/PageHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LiveQuizRanking from './LiveQuizRanking.vue'
import type { LiveQuizStanding } from '@/api/generated/schema'

/**
 * The end of a live quiz on the projector: a podium for the first three, second on the left and third on the right
 * as on a real one, and the whole ranking below it.
 */
const props = defineProps<{
  title: string
  ranking: LiveQuizStanding[]
}>()

const { t } = useI18n()

/** Where on the podium the first three stand, left to right, and how each place looks; a tie shares its step. */
const ARRANGEMENT = [1, 0, 2]
const STEP_BY_PLACE: Readonly<Record<number, { height: string; colour: string }>> = {
  1: { height: 'h-56', colour: 'bg-primary text-primary-text' },
  2: { height: 'h-40', colour: 'bg-bg-light-accent dark:bg-bg-dark-accent' },
  3: { height: 'h-28', colour: 'bg-warning-accent text-warning-accent-text' },
}

const podium = computed(() => ARRANGEMENT
  .map(at => ({ at, standing: props.ranking[at] }))
  .filter(step => step.standing)
  .map(step => ({ ...step, ...STEP_BY_PLACE[Math.min(3, step.standing!.place)]! })))
</script>

<template>
  <div class="flex flex-col gap-8" data-testid="live-podium">
    <PageHeader>{{ title }}</PageHeader>
    <div class="flex items-end justify-center gap-4">
      <div v-for="step in podium" :key="step.at" class="flex flex-col items-center gap-2 w-40 sm:w-56" data-testid="live-podium-step">
        <span class="text-2xl font-semibold text-center">{{ step.standing!.name }}</span>
        <span class="text-xl tabular-nums">{{ t('quiz.live.points', { points: step.standing!.total }) }}</span>
        <div :class="[step.height, step.colour]" class="w-full rounded-t-xl flex items-start justify-center pt-3 text-5xl font-bold">
          {{ step.standing!.place }}
        </div>
      </div>
    </div>
    <SubHeader>{{ t('quiz.live.host.ranking') }}</SubHeader>
    <LiveQuizRanking :standings="ranking"/>
  </div>
</template>
