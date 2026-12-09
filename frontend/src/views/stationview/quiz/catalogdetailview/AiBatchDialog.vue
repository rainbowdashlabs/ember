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
import type {QuizQuestion} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {ensureAiCredentials} from '@/util/aiCredentials'
import {pollAiJob} from '@/components/quiz/pollAiJob'
import {FailureKind, type Failure} from '@/util/failure'

/**
 * Has the AI work through the selected questions without changing what they ask: check them for flaws, which it
 * files as notes, or rate how hard they are, which it keeps at once. It shows what came of it. The work carries on
 * when the dialog is closed; its notes and levels show once the catalog is read again.
 */
const show = defineModel<boolean>('show', {required: true})

const props = withDefaults(defineProps<{
  /** What the AI does with each question. */
  mode?: 'check' | 'rate'
  questions: QuizQuestion[]
  /** How many selected questions were left out, being built around a picture the AI cannot read. */
  leftOut?: number
  /** How long to wait between two polls, shorter in tests. */
  pollMillis?: number
}>(), {mode: 'check', pollMillis: 1500, leftOut: 0})

const emit = defineEmits<{
  finished: []
}>()

const {t} = useI18n()

interface BatchResult {
  questionId: number
  failure?: string | null
  findings?: number
  difficulty?: number | null
}

const results = ref<BatchResult[]>([])
const noKey = ref<Failure | null>(null)
const finished = ref(false)
/** The mode of the run under way, kept for its whole run so a later choice of the other mode cannot redirect it. */
const runMode = ref<'check' | 'rate'>(props.mode)
const mode = computed(() => (running.value || finished.value ? runMode.value : props.mode))
const checked = ref<QuizQuestion[]>([])

const findings = computed(() => results.value.reduce((sum, result) => sum + (result.findings ?? 0), 0))
const summary = computed(() => mode.value === 'check'
  ? t('quiz.check.summary', {checked: results.value.length - failures.value.length, findings: findings.value})
  : t('quiz.rate.summary', {rated: results.value.length - failures.value.length}))
const failures = computed(() => results.value.filter(result => result.failure))

function titleOf(questionId: number): string {
  return checked.value.find(question => question.id === questionId)?.title ?? `#${questionId}`
}

const {running, failure, clearError, run} = useAsyncAction(async () => {
  const credentials = await ensureAiCredentials()
  if (!credentials.available) {
    noKey.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return false
  }
  checked.value = [...props.questions]
  const request = {
    questionIds: checked.value.map(question => question.id),
    provider: credentials.provider,
    model: credentials.model || null,
  }
  const thisRun = props.mode
  runMode.value = thisRun
  const jobId = thisRun === 'check' ? await ai.startCheck(request) : await ai.startRating(request)
  const poll = (): Promise<{results: BatchResult[]; done: boolean}> =>
    thisRun === 'check' ? ai.pollCheck(jobId) : ai.pollRating(jobId)
  try {
    await pollAiJob(poll, batch => {
      results.value = [...results.value, ...batch]
    }, props.pollMillis)
  } finally {
    finished.value = true
    emit('finished')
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
      <SubHeader>{{ t(`quiz.${mode}.batchTitle`) }}</SubHeader>
      <MutedText>{{ questions.length }} {{ t('quiz.batch.selected') }}</MutedText>
      <FieldHint>{{ t(`quiz.${mode}.batchHint`) }}</FieldHint>
      <MutedText v-if="leftOut" tag="p" size="sm" data-testid="ai-pictures-left-out">{{ t('quiz.ai.picturesLeftOut', {count: leftOut}) }}</MutedText>
      <Alert v-if="finished" variant="info" data-testid="ai-batch-summary">
        {{ summary }}
      </Alert>
      <Alert v-if="failures.length > 0" variant="error" data-testid="ai-batch-failures">
        <p>{{ t(`quiz.${mode}.failed`, {count: failures.length}) }}</p>
        <p v-for="failed in failures" :key="failed.questionId">{{ titleOf(failed.questionId) }}: {{ failed.failure }}</p>
      </Alert>
      <FailureAlert :failure="noKey ?? failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ finished ? t('common.close') : t('common.cancel') }}</SecondaryButton>
        <PrimaryButton v-if="!finished" :icon="mode === 'check' ? ['fas', 'magnifying-glass'] : ['fas', 'gauge']" :disabled="running || questions.length === 0" data-testid="ai-batch-start" @click="run">
          {{ running ? t(`quiz.${mode}.progress`, {done: results.length, total: questions.length}) : t(`quiz.${mode}.start`) }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
