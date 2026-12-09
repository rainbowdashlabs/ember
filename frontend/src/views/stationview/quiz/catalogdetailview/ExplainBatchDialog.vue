/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import { ai, quiz } from '@/api'
import type { ExplanationDraft, QuizQuestion } from '@/api/generated/schema'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { ensureAiCredentials } from '@/util/aiCredentials'
import { pollAiJob } from '@/components/quiz/pollAiJob'
import { FailureKind, type Failure } from '@/util/failure'
import ExplanationDraftRow from './explainbatchdialog/ExplanationDraftRow.vue'

/**
 * Has the AI draft why the answers of the selected questions are right and shows each draft beside the explanation
 * the question has now. Nothing is kept until the drafts are taken: the ones left ticked, as corrected, are saved.
 */
const show = defineModel<boolean>('show', {required: true})

const props = withDefaults(defineProps<{
  questions: QuizQuestion[]
  /** How many selected questions were left out, being built around a picture the AI cannot read. */
  leftOut?: number
  /** How long to wait between two polls, shorter in tests. */
  pollMillis?: number
}>(), {pollMillis: 1500, leftOut: 0})

const emit = defineEmits<{
  saved: []
}>()

const { t } = useI18n()

interface Review {
  question: QuizQuestion
  draft: string
  accepted: boolean
}

const reviews = ref<Review[]>([])
const failures = ref<ExplanationDraft[]>([])
const noKey = ref<Failure | null>(null)
const finished = ref(false)
const taken = computed(() => reviews.value.filter(review => review.accepted && review.draft.trim()))

function collect(batch: ExplanationDraft[]) {
  for (const result of batch) {
    const question = props.questions.find(candidate => candidate.id === result.questionId)
    if (result.explanation && question) reviews.value.push({question, draft: result.explanation, accepted: true})
    else failures.value.push(result)
  }
}

const { running, failure, clearError, run } = useAsyncAction(async () => {
  const credentials = await ensureAiCredentials()
  if (!credentials.available) {
    noKey.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return false
  }
  const jobId = await ai.startExplaining({
    questionIds: props.questions.map(question => question.id),
    provider: credentials.provider,
    model: credentials.model || null,
  })
  try {
    await pollAiJob(() => ai.pollExplaining(jobId), collect, props.pollMillis)
  } finally {
    finished.value = true
  }
  return true
})

const { running: saving, failure: saveFailure, run: save } = useAsyncAction(async () => {
  for (const review of taken.value) await quiz.saveExplanation(review.question.id, review.draft.trim(), true)
  emit('saved')
  show.value = false
  return true
})

function titleOf(questionId: number): string {
  return props.questions.find(question => question.id === questionId)?.title ?? `#${questionId}`
}

watch(show, open => {
  if (!open || running.value) return
  clearError()
  noKey.value = null
  reviews.value = []
  failures.value = []
  finished.value = false
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.explain.batchTitle') }}</SubHeader>
      <FieldHint>{{ t('quiz.explain.batchHint') }}</FieldHint>
      <MutedText v-if="leftOut" tag="p" size="sm" data-testid="ai-pictures-left-out">{{ t('quiz.ai.picturesLeftOut', {count: leftOut}) }}</MutedText>
      <ExplanationDraftRow
        v-for="review in reviews"
        :key="review.question.id"
        v-model:accepted="review.accepted"
        v-model:draft="review.draft"
        :title="review.question.title"
        :current="review.question.explanation"
      />
      <Alert v-if="failures.length > 0" variant="error" data-testid="explain-batch-failures">
        <p>{{ t('quiz.explain.failed', {count: failures.length}) }}</p>
        <p v-for="failed in failures" :key="failed.questionId">{{ titleOf(failed.questionId) }}: {{ failed.failure }}</p>
      </Alert>
      <FailureAlert :failure="noKey ?? failure ?? saveFailure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton v-if="!finished" :icon="['fas', 'lightbulb']" :disabled="running || questions.length === 0" data-testid="explain-batch-start" @click="run">
          {{ running ? t('quiz.explain.progress', {done: reviews.length + failures.length, total: questions.length}) : t('quiz.explain.start') }}
        </PrimaryButton>
        <PrimaryButton v-else :icon="['fas', 'check']" :disabled="saving || taken.length === 0" data-testid="explain-batch-save" @click="save">
          {{ t('quiz.explain.save', {count: taken.length}) }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
