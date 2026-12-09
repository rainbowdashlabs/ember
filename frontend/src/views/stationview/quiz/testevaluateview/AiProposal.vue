/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import { QuizQuestionType, StationPermission, type QuizQuestion, type QuizTestAnswer } from '@/api/generated/schema'
import { useSession } from '@/composables/useSession'
import SampleAnswerDialog from './SampleAnswerDialog.vue'

/**
 * What the AI proposed for an answer, beside its points: the points and why, a button that takes them into the
 * field, and once the field holds them a small mark. An answer the AI found right but missing from the sample
 * answers can be added to them.
 */
const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer
  /** The points the field holds now. */
  points: number
}>()

const emit = defineEmits<{
  take: [points: number]
  /** The parts the AI found right, by index, for a gap text or an enumeration judged part by part. */
  takeParts: [right: number[]]
}>()

const { t } = useI18n()
const { hasPermission } = useSession()

const showSample = ref(false)
const taken = computed(() => props.answer.aiPoints !== null && props.points === props.answer.aiPoints)
const answerText = computed(() => {
  try {
    const parsed = JSON.parse(props.answer.answer) as {text?: string}
    return parsed.text ?? ''
  } catch {
    return ''
  }
})
/** Takes the proposed points, and for a proposal by parts the marks of each part as well. */
function takeProposal() {
  if (props.answer.aiParts) {
    emit('takeParts', props.answer.aiParts.flatMap((right, index) => right ? [index] : []))
  }
  emit('take', props.answer.aiPoints!)
}

const offersSample = computed(() => props.answer.aiBeyondSamples
  && props.question.quizQuestionType === QuizQuestionType.FREE_ANSWER
  && hasPermission(StationPermission.TEST_CATALOG_EDIT))
</script>

<template>
  <div v-if="answer.aiPoints !== null" class="space-y-1 rounded-theme border border-info/40 bg-info/10 p-2 text-sm" data-testid="ai-proposal">
    <p class="flex items-center gap-2 font-medium">
      <font-awesome-icon :icon="['fas', 'wand-magic-sparkles']" class="text-info" />
      <span v-if="taken" data-testid="ai-proposal-taken">{{ t('quiz.aiGrade.taken') }}</span>
      <span v-else>{{ t('quiz.aiGrade.proposal', {points: answer.aiPoints, max: question.points}) }}</span>
      <span v-if="answer.aiParts && !taken" class="text-xs text-(--text-muted)" data-testid="ai-proposal-parts">
        {{ t('quiz.aiGrade.partsRight', {right: answer.aiParts.filter(Boolean).length, total: answer.aiParts.length}) }}
      </span>
    </p>
    <ButtonRow v-if="!taken || offersSample">
      <SecondaryButton v-if="!taken" compact :icon="['fas', 'check']" data-testid="ai-proposal-take" @click="takeProposal">
        {{ t('quiz.aiGrade.take') }}
      </SecondaryButton>
      <SecondaryButton v-if="offersSample" compact :icon="['fas', 'plus']" data-testid="ai-proposal-sample" @click="showSample = true">
        {{ t('quiz.aiGrade.addSample') }}
      </SecondaryButton>
    </ButtonRow>
    <p v-if="answer.aiReason" class="text-(--text-muted)">{{ answer.aiReason }}</p>
    <SampleAnswerDialog v-model:show="showSample" :question-id="question.id" :answer="answerText" />
  </div>
</template>
