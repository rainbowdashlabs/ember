/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import GenPreviewCard from './GenPreviewCard.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {Failure} from '@/util/failure'
import type {GenerationShape, QuizQuestionType, QuizSourceRef} from '@/api/generated/schema'

export interface GenPreview {
  title: string
  config: string
  quizQuestionType: QuizQuestionType
  categoryId: number | null
  /** The parts the question was asked with, which writing it again asks for once more. */
  shape: GenerationShape | null
  /** The level the question was written at, which it is saved with; none without a range. */
  difficulty: number | null
  accepted: boolean
  /** The wiki passages the AI agent rested the question on, saved with it. */
  sources?: QuizSourceRef[]
  /** Whether the AI agent wrote the question from general knowledge, without a wiki source. */
  generalKnowledge?: boolean
  /** Whether the question is in the catalog already, saved from this review or an earlier one. */
  saved?: boolean
}

const props = withDefaults(defineProps<{
  previews: GenPreview[]
  generating: boolean
  regeneratingIndex: number | null
  progressTotal: number
  failure: Failure | null
  /** Whether a single question can be written again; the agent's proposals cannot. */
  regeneratable?: boolean
  /** Whether the reader may save the accepted questions into the catalog. */
  savable?: boolean
}>(), {regeneratable: true, savable: true})

const emit = defineEmits<{
  toggle: [index: number]
  regenerate: [index: number]
  save: []
  back: []
}>()

const {t} = useI18n()

const acceptedCount = computed(() => props.previews.filter(q => q.accepted).length)
</script>

<template>
  <div class="space-y-3">
    <div v-if="props.generating" class="space-y-2">
      <div class="flex justify-between text-xs text-(--text-muted)">
        <span>{{ t('quiz.ai.generating') }}</span>
        <span>{{ props.previews.length }} / {{ props.progressTotal }}</span>
      </div>
      <div class="w-full h-2 rounded-full bg-bg-light-accent dark:bg-bg-dark-accent overflow-hidden">
        <div class="h-full rounded-full bg-primary transition-all duration-300"
             :style="{ width: `${props.progressTotal > 0 ? (props.previews.length / props.progressTotal) * 100 : 0}%` }"/>
      </div>
    </div>

    <p v-if="!props.generating" class="text-sm text-(--text-muted)">{{ t('quiz.ai.reviewHint') }}</p>
    <div class="space-y-2">
      <GenPreviewCard
          v-for="(q, idx) in props.previews"
          :key="idx"
          :preview="q"
          :regenerating="props.regeneratingIndex === idx"
          :regeneratable="props.regeneratable"
          @toggle="emit('toggle', idx)"
          @regenerate="emit('regenerate', idx)"
      />
    </div>
    <FailureAlert :failure="props.failure"/>
    <div class="flex items-center justify-between pt-2 border-t border-bg-light-accent dark:border-bg-dark-accent">
      <div class="flex gap-2">
        <SecondaryButton :icon="['fas', 'chevron-left']" @click="emit('back')">
          {{ t('common.back') }}
        </SecondaryButton>
      </div>
      <ButtonRow v-if="props.savable" align="end">
        <span class="text-xs text-(--text-muted)">{{ acceptedCount }} / {{ props.previews.length }}</span>
        <PrimaryButton :disabled="props.generating || acceptedCount === 0" @click="emit('save')">
          <Spinner v-if="props.generating" size="sm" class="mr-1"/>
          <font-awesome-icon v-else :icon="['fas', 'check']" class="mr-1"/>
          {{ t('quiz.ai.acceptSelected') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </div>
</template>
