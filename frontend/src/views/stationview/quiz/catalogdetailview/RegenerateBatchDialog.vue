/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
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
import TargetDifficultySelect from '@/components/quiz/TargetDifficultySelect.vue'
import {ai} from '@/api'
import type {GenerationShape, QuizQuestion, QuizQuestionType, RegenerationResult} from '@/api/generated/schema'
import GenerationShapeFields from '@/components/quiz/GenerationShapeFields.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import {rememberShape, rememberedShapeOf, shapeFieldsOf, shapeFits} from '@/components/quiz/generationShape'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {ensureAiCredentials} from '@/util/aiCredentials'
import {pollAiJob} from '@/components/quiz/pollAiJob'
import {describeFailure, FailureKind, type Failure} from '@/util/failure'

/**
 * Has the AI write the selected questions again, with one note for all of them, and hands on what came of each
 * once every question is done. Nothing is saved here; the proposals go to a review. A run carries on when the
 * dialog is closed and still hands on its proposals, since each of them was paid for. A poll that fails is tried
 * again a few times; when it keeps failing, what was collected so far is handed on. Per type among the selected
 * questions, the questions keep their own size, or all of that type are written with parts chosen here, which
 * start from what this browser chose last for the type.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  questions: QuizQuestion[]
  /** How many selected questions were left out, being built around a picture the AI cannot read. */
  leftOut?: number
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
const difficulty = ref<number | null>(null)
const done = ref(0)

/** The parts chosen per type among the selected questions; a type without an entry keeps each question's own size. */
const chosen = ref<Partial<Record<QuizQuestionType, GenerationShape>>>({})

/** The types among the selected questions that have parts to choose, each with how many questions it holds. */
const types = computed(() => {
  const counts = new Map<QuizQuestionType, number>()
  for (const question of props.questions) {
    if (shapeFieldsOf(question.quizQuestionType).length === 0) continue
    counts.set(question.quizQuestionType, (counts.get(question.quizQuestionType) ?? 0) + 1)
  }
  return [...counts].map(([type, count]) => ({type, count}))
})

const shapesFit = computed(() => Object.entries(chosen.value)
  .every(([type, shape]) => shapeFits(type as QuizQuestionType, shape)))

function keepOwnSize(type: QuizQuestionType, keep: boolean) {
  const kept = Object.entries(chosen.value).filter(([other]) => other !== type)
  chosen.value = Object.fromEntries(keep ? kept : [...kept, [type, rememberedShapeOf(type)]])
}

function setShape(type: QuizQuestionType, shape: GenerationShape) {
  chosen.value = {...chosen.value, [type]: shape}
}

const noKey = ref<Failure | null>(null)

const {running, failure, clearError, run} = useAsyncAction(async () => {
  const questions = [...props.questions]
  const notes = props.notes ?? null
  const reportIds = props.reportIds ?? new Map<number, number[]>()
  const credentials = await ensureAiCredentials()
  if (!credentials.available) {
    noKey.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return false
  }
  for (const [type, shape] of Object.entries(chosen.value)) rememberShape(type as QuizQuestionType, shape)
  const jobId = await ai.startRegeneration({
    questionIds: questions.map(question => question.id),
    provider: credentials.provider,
    model: credentials.model || null,
    note: note.value.trim() || null,
    notes,
    shapes: Object.keys(chosen.value).length > 0 ? chosen.value : null,
    difficulty: difficulty.value,
  })
  const results: RegenerationResult[] = []
  try {
    await pollAiJob(() => ai.pollRegeneration(jobId), batch => {
      results.push(...batch)
      done.value = results.length
    }, props.pollMillis ?? 1500)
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
  if (!open || running.value) return
  clearError()
  noKey.value = null
  note.value = ''
  difficulty.value = null
  done.value = 0
  chosen.value = {}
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
        <MutedText v-if="leftOut" tag="p" size="sm" data-testid="ai-pictures-left-out">{{ t('quiz.ai.picturesLeftOut', {count: leftOut}) }}</MutedText>
        <FieldHint v-if="notes" class="mt-1" data-testid="regenerate-batch-report-hint">{{ t('quiz.regenerate.reportNotesHint') }}</FieldHint>
      </div>
      <div v-for="entry in types" :key="entry.type" class="space-y-2" :data-testid="`regenerate-batch-type-${entry.type}`">
        <ToggleSetting :model-value="!chosen[entry.type]"
                       :label="t('quiz.regenerate.keepOwnSize', {type: t(`quiz.questionTypes.${entry.type}`), count: entry.count})"
                       @update:model-value="(keep: boolean) => keepOwnSize(entry.type, keep)" />
        <GenerationShapeFields v-if="chosen[entry.type]" :model-value="chosen[entry.type]!" :type="entry.type"
                               @update:model-value="(shape: GenerationShape) => setShape(entry.type, shape)" />
      </div>
      <TargetDifficultySelect v-model="difficulty" />
      <FailureAlert :failure="noKey ?? failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'rotate']" :disabled="running || questions.length === 0 || !shapesFit" data-testid="regenerate-batch-start" @click="run">
          {{ running ? t('quiz.regenerate.progress', {done, total: questions.length}) : t('quiz.regenerate.start') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
