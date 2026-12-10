/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type { LiveQuizResult } from '@/api/generated/schema'

/**
 * A participant's result on the phone: after a question whether it was right, partly right, wrong or unanswered
 * with the points it gave, and at the end only the place and the points of the whole quiz.
 */
const props = defineProps<{
  result: LiveQuizResult
  final: boolean
}>()

const { t } = useI18n()

const outcome = computed(() => {
  const share = props.result.share
  if (share === null) return { key: 'silent', icon: ['fas', 'clock'], colour: 'text-(--text-muted)' }
  if (share >= 1) return { key: 'right', icon: ['fas', 'check-circle'], colour: 'text-success' }
  if (share > 0) return { key: 'partly', icon: ['fas', 'circle-half-stroke'], colour: 'text-warning' }
  return { key: 'wrong', icon: ['fas', 'circle-xmark'], colour: 'text-error' }
})
</script>

<template>
  <div class="text-center space-y-3 py-4" data-testid="live-phone-result">
    <template v-if="!final">
      <AppIcon :icon="outcome.icon" :class="outcome.colour" class="text-6xl" />
      <SubHeader :data-outcome="outcome.key" data-testid="live-phone-outcome">{{ t(`quiz.live.phone.${outcome.key}`) }}</SubHeader>
      <p class="text-2xl font-semibold tabular-nums" data-testid="live-phone-gained">+{{ result.gained }}</p>
    </template>
    <SubHeader v-else>{{ t('quiz.live.phone.finished') }}</SubHeader>
    <p class="text-xl" data-testid="live-phone-place">{{ t('quiz.live.phone.place', { place: result.place, of: result.of }) }}</p>
    <p class="text-xl tabular-nums">{{ t('quiz.live.points', { points: result.total }) }}</p>
  </div>
</template>
