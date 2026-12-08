/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {ai} from '@/api'
import type {QuestionCheckResult, QuizQuestion} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {loadAiCredentials} from '@/util/aiCredentials'
import {pollAiJob} from '@/components/quiz/pollAiJob'
import {FailureKind, type Failure} from '@/util/failure'

/**
 * Has the AI check the selected questions for flaws, which it files as notes on each question, and shows what came
 * of it. The check carries on when the dialog is closed; the notes it files show once the catalog is read again.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  questions: QuizQuestion[]
  /** How long to wait between two polls, shorter in tests. */
  pollMillis?: number
}>()

const emit = defineEmits<{
  checked: []
}>()

const {t} = useI18n()

const results = ref<QuestionCheckResult[]>([])
const noKey = ref<Failure | null>(null)
const finished = ref(false)
const checked = ref<QuizQuestion[]>([])

const findings = computed(() => results.value.reduce((sum, result) => sum + result.findings, 0))
const failures = computed(() => results.value.filter(result => result.failure))

function titleOf(questionId: number): string {
  return checked.value.find(question => question.id === questionId)?.title ?? `#${questionId}`
}

const {running, failure, clearError, run} = useAsyncAction(async () => {
  const credentials = await loadAiCredentials()
  if (!credentials.available) {
    noKey.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return false
  }
  checked.value = [...props.questions]
  const jobId = await ai.startCheck({
    questionIds: checked.value.map(question => question.id),
    provider: credentials.provider,
    model: credentials.model || null,
  })
  try {
    await pollAiJob(() => ai.pollCheck(jobId), batch => {
      results.value = [...results.value, ...batch]
    }, props.pollMillis ?? 1500)
  } finally {
    finished.value = true
    emit('checked')
  }
  return true
})

watch(show, open => {
  if (!open || running.value) return
  clearError()
  noKey.value = null
  results.value = []
  finished.value = false
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.check.batchTitle') }}</SubHeader>
      <MutedText>{{ questions.length }} {{ t('quiz.batch.selected') }}</MutedText>
      <FieldHint>{{ t('quiz.check.batchHint') }}</FieldHint>
      <Alert v-if="finished" variant="info" data-testid="check-batch-summary">
        {{ t('quiz.check.summary', {checked: results.length - failures.length, findings}) }}
      </Alert>
      <Alert v-if="failures.length > 0" variant="error" data-testid="check-batch-failures">
        <p>{{ t('quiz.check.failed', {count: failures.length}) }}</p>
        <p v-for="failed in failures" :key="failed.questionId">{{ titleOf(failed.questionId) }}: {{ failed.failure }}</p>
      </Alert>
      <FailureAlert :failure="noKey ?? failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ finished ? t('common.close') : t('common.cancel') }}</SecondaryButton>
        <PrimaryButton v-if="!finished" :icon="['fas', 'magnifying-glass']" :disabled="running || questions.length === 0" data-testid="check-batch-start" @click="run">
          {{ running ? t('quiz.check.progress', {done: results.length, total: questions.length}) : t('quiz.check.start') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
