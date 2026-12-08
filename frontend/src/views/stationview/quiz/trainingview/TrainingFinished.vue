/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import { TrainingOutcome, type TrainingVerdict } from '@/api/generated/schema'

/** The end of a training session: how the answers went, as one bar, and how many questions moved up or down. */
const props = defineProps<{
  verdicts: TrainingVerdict[]
}>()

defineEmits<{
  restart: []
}>()

const { t } = useI18n()

const counts = computed(() => ({
  right: props.verdicts.filter(verdict => verdict.outcome === TrainingOutcome.RIGHT).length,
  partly: props.verdicts.filter(verdict => verdict.outcome === TrainingOutcome.PARTLY).length,
  wrong: props.verdicts.filter(verdict => verdict.outcome === TrainingOutcome.WRONG).length,
}))
const segments = computed(() => [
  { key: 'right', count: counts.value.right, colour: 'bg-success' },
  { key: 'partly', count: counts.value.partly, colour: 'bg-info' },
  { key: 'wrong', count: counts.value.wrong, colour: 'bg-error' },
].filter(segment => segment.count > 0))
const up = computed(() => props.verdicts.filter(verdict => verdict.boxAfter > verdict.boxBefore).length)
const down = computed(() => props.verdicts.filter(verdict => verdict.boxAfter < verdict.boxBefore).length)
</script>

<template>
  <SuccessContainer>
    <div class="text-center space-y-4 py-4">
      <font-awesome-icon :icon="['fas', 'check']" class="text-4xl" />
      <SubHeader>{{ t('quiz.training.finished') }}</SubHeader>
      <div v-if="verdicts.length > 0" class="mx-auto max-w-md space-y-2" data-testid="training-summary">
        <div class="flex h-3 overflow-hidden rounded-full">
          <span v-for="segment in segments" :key="segment.key" :class="segment.colour" :style="{ width: `${(segment.count / verdicts.length) * 100}%` }" />
        </div>
        <p class="text-sm">{{ t('quiz.training.summary', counts) }}</p>
        <p class="text-sm text-(--text-muted)">{{ t('quiz.training.moved', { up, down }) }}</p>
      </div>
      <div class="flex justify-center">
        <SecondaryButton :icon="['fas', 'rotate']" @click="$emit('restart')">
          {{ t('quiz.training.restart') }}
        </SecondaryButton>
      </div>
    </div>
  </SuccessContainer>
</template>
