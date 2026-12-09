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
import {ai} from '@/api'
import type {GenerationShape, QuizQuestion, RegeneratedQuestion} from '@/api/generated/schema'
import GenerationShapeFields from '@/components/quiz/GenerationShapeFields.vue'
import TargetDifficultySelect from '@/components/quiz/TargetDifficultySelect.vue'
import {shapeFits} from '@/components/quiz/generationShape'
import {ownShapeOf} from '@/components/quiz/ownShape'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {ensureAiCredentials} from '@/util/aiCredentials'
import {FailureKind, type Failure} from '@/util/failure'

/**
 * Has the AI write a question again as its own type, with an optional note on what to correct and the parts it is
 * built of, offered as on the generation page and starting from the question's own size. The rewritten
 * question is handed on unsaved, so it opens in the editor with its changes marked. A rewrite that arrives after the
 * dialog was closed is dropped, so it cannot replace a question somebody has opened since.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  question: QuizQuestion | null
  /** What to correct, filled in when the dialog is opened from a report. */
  initialNote?: string
}>()

const emit = defineEmits<{
  proposed: [question: QuizQuestion, proposal: RegeneratedQuestion]
}>()

const {t} = useI18n()

const note = ref('')
const shape = ref<GenerationShape>({})
const difficulty = ref<number | null>(null)
const noKey = ref<Failure | null>(null)

const {running, failure, clearError, run} = useAsyncAction(async () => {
  const question = props.question
  if (!question) return false
  const credentials = await ensureAiCredentials()
  if (!credentials.available) {
    noKey.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return false
  }
  const proposal = await ai.regenerateQuestion({
    questionId: question.id,
    provider: credentials.provider,
    model: credentials.model || null,
    note: note.value.trim() || null,
    shape: shape.value,
    difficulty: difficulty.value,
  })
  if (!show.value || props.question?.id !== question.id) return false
  emit('proposed', question, proposal)
  show.value = false
  return true
})

watch([show, () => props.question?.id], ([open]) => {
  if (!open) return
  clearError()
  noKey.value = null
  note.value = props.initialNote ?? ''
  shape.value = props.question ? ownShapeOf(props.question) : {}
  difficulty.value = null
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.regenerate.title') }}</SubHeader>
      <p v-if="question" class="text-sm">{{ question.title }}</p>
      <div>
        <FieldLabel hint class="mb-1">{{ t('quiz.regenerate.note') }}</FieldLabel>
        <TextAreaInput v-model="note" :placeholder="t('quiz.regenerate.notePlaceholder')" data-testid="regenerate-note" />
        <FieldHint class="mt-1">{{ t('quiz.regenerate.hint') }}</FieldHint>
      </div>
      <GenerationShapeFields v-if="question" v-model="shape" :type="question.quizQuestionType" />
      <TargetDifficultySelect v-model="difficulty" />
      <FailureAlert :failure="noKey ?? failure" />
      <ButtonRow pair align="end">
        <SecondaryButton :disabled="running" @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'rotate']" :disabled="running || (!!question && !shapeFits(question.quizQuestionType, shape))" data-testid="regenerate-start" @click="run">
          {{ running ? t('quiz.regenerate.running') : t('quiz.regenerate.start') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
