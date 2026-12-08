/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {ai} from '@/api'
import type {QuizQuestion, RegenerationResult} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {loadAiCredentials} from '@/util/aiCredentials'
import {describeFailure, FailureKind, type Failure} from '@/util/failure'

/**
 * Has the AI write the selected questions again, with one note for all of them, and hands on what came of each
 * once every question is done. Nothing is saved here; the proposals go to a review. A run carries on when the
 * dialog is closed and still hands on its proposals, since each of them was paid for. A poll that fails is tried
 * again a few times; when it keeps failing, what was collected so far is handed on.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  questions: QuizQuestion[]
  /** What to correct in single questions, by question id, as their reports name it. */
  notes?: Record<number, string>
  /** The reports each question's note comes from, handed on with the results, so taking a proposal closes them. */
  reportIds?: ReadonlyMap<number, number[]>
  /** How long to wait between two polls, shorter in tests. */
  pollMillis?: number
}>()

const emit = defineEmits<{
  finished: [results: RegenerationResult[], reportIds: ReadonlyMap<number, number[]>]
}>()

const {t} = useI18n()

const note = ref('')
const done = ref(0)
const noKey = ref<Failure | null>(null)

const POLL_ATTEMPTS = 3

async function pollWithRetry(jobId: string) {
  for (let attempt = 1; ; attempt++) {
    try {
      return await ai.pollRegeneration(jobId)
    } catch (e) {
      if (attempt >= POLL_ATTEMPTS) throw e
      await new Promise(resolve => setTimeout(resolve, props.pollMillis ?? 1500))
    }
  }
}

const {running, failure, clearError, run} = useAsyncAction(async () => {
  const questions = [...props.questions]
  const notes = props.notes ?? null
  const reportIds = props.reportIds ?? new Map<number, number[]>()
  const credentials = await loadAiCredentials()
  if (!credentials.available) {
    noKey.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return false
  }
  const jobId = await ai.startRegeneration({
    questionIds: questions.map(question => question.id),
    provider: credentials.provider,
    model: credentials.model || null,
    note: note.value.trim() || null,
    notes,
  })
  const results: RegenerationResult[] = []
  try {
    for (;;) {
      await new Promise(resolve => setTimeout(resolve, props.pollMillis ?? 1500))
      const poll = await pollWithRetry(jobId)
      results.push(...poll.results)
      done.value = results.length
      if (poll.done) break
    }
  } catch (e) {
    const answered = new Set(results.map(result => result.questionId))
    const reason = describeFailure(e, t).message
    results.push(...questions.filter(question => !answered.has(question.id)).map(question => ({questionId: question.id, proposal: null, failure: reason})))
    throw e
  } finally {
    if (results.length > 0) emit('finished', results, reportIds)
  }
  show.value = false
  return true
})

watch(show, open => {
  if (!open) return
  clearError()
  noKey.value = null
  note.value = ''
  done.value = 0
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.regenerate.batchTitle') }}</SubHeader>
      <MutedText>{{ questions.length }} {{ t('quiz.batch.selected') }}</MutedText>
      <div>
        <FieldLabel hint class="mb-1">{{ t('quiz.regenerate.noteForAll') }}</FieldLabel>
        <TextAreaInput v-model="note" :placeholder="t('quiz.regenerate.notePlaceholder')" data-testid="regenerate-batch-note" />
        <FieldHint class="mt-1">{{ t('quiz.regenerate.batchHint') }}</FieldHint>
        <FieldHint v-if="notes" class="mt-1" data-testid="regenerate-batch-report-hint">{{ t('quiz.regenerate.reportNotesHint') }}</FieldHint>
      </div>
      <FailureAlert :failure="noKey ?? failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'rotate']" :disabled="running || questions.length === 0" data-testid="regenerate-batch-start" @click="run">
          {{ running ? t('quiz.regenerate.progress', {done, total: questions.length}) : t('quiz.regenerate.start') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
