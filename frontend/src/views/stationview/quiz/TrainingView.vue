/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {hasLeftDistractors, leftEntriesOf, rightEntriesOf} from '@/components/quiz/connectEntries'
import { ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TrainingCatalogSelect from './trainingview/TrainingCatalogSelect.vue'
import TrainingActiveSession from './trainingview/TrainingActiveSession.vue'
import TrainingFinished from './trainingview/TrainingFinished.vue'
import {isQuizQuestionOf} from '@/api/quiz'
import {QuizQuestionType, type QuizCatalog, type QuizQuestion} from '@/api/generated/schema'
import { quiz } from '@/api'
import { useConfigPanel } from '@/composables/useConfigPanel'
import { moveWithin } from '@/util/reorder'
import { describeFailure } from '@/util/failure'

const { t } = useI18n()

const phase = ref<'select' | 'training' | 'finished'>('select')

/** The chosen catalogues hold nothing to practise on. The reader's own pick, so no fault of ours. */
const noQuestions = ref(false)
const { config: catalogs, loading, failure } = useConfigPanel<QuizCatalog[]>({
  initial: [],
  fetch: () => quiz.listTrainingCatalogs(),
})
const selectedCatalogIds = ref<Set<number>>(new Set())
const questions = ref<QuizQuestion[]>([])
const currentIndex = ref(0)
const showAnswer = ref(false)
const userAnswer = ref('')
const userMcSelections = ref<Set<number>>(new Set())
const userTfAnswer = ref<boolean | null>(null)
const userOrderItems = ref<number[]>([])
const userConnectPairs = ref<Record<string, string>>({})
const userFillGaps = ref<Record<string, string>>({})
const mcDisplayOrder = ref<number[]>([])
const connectRightOrder = ref<number[]>([])
const connectLeftOrder = ref<number[]>([])

const currentQuestion = computed(() => questions.value[currentIndex.value] ?? null)
const progress = computed(() => `${currentIndex.value + 1} / ${questions.value.length}`)
const progressPercent = computed(() =>
  questions.value.length > 0 ? ((currentIndex.value + 1) / questions.value.length) * 100 : 0
)

function toggleCatalog(id: number) {
  const next = new Set(selectedCatalogIds.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  selectedCatalogIds.value = next
}

function shuffle<T>(array: T[]): T[] {
  const result = [...array]
  for (let i = result.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    const current = result[i]!
    result[i] = result[j]!
    result[j] = current
  }
  return result
}

function initQuestionState(question: QuizQuestion) {
  if (isQuizQuestionOf(question, QuizQuestionType.MULTIPLE_CHOICE)) {
    mcDisplayOrder.value = shuffle((question.config.options ?? []).map((_, i) => i))
  } else {
    mcDisplayOrder.value = []
  }
  if (isQuizQuestionOf(question, QuizQuestionType.ORDERING)) {
    userOrderItems.value = shuffle((question.config.items ?? []).map((_, i) => i))
  } else if (isQuizQuestionOf(question, QuizQuestionType.CONNECT)) {
    userConnectPairs.value = {}
    connectRightOrder.value = shuffle(rightEntriesOf(question.config).map((_, i) => i))
    connectLeftOrder.value = hasLeftDistractors(question.config)
      ? shuffle(leftEntriesOf(question.config).map((_, i) => i))
      : []
  } else {
    connectRightOrder.value = []
    connectLeftOrder.value = []
  }
}

function resetUserInput() {
  showAnswer.value = false
  userAnswer.value = ''
  userMcSelections.value = new Set()
  userTfAnswer.value = null
  userOrderItems.value = []
  userConnectPairs.value = {}
  userFillGaps.value = {}
}

function reorderItems(fromIndex: number, toIndex: number) {
  userOrderItems.value = moveWithin(userOrderItems.value, fromIndex, toIndex)
}

function setConnectPair(leftIndex: number, rightValue: string) {
  userConnectPairs.value = { ...userConnectPairs.value, [String(leftIndex)]: rightValue }
}

function setFillGap(gapIndex: number, value: string) {
  userFillGaps.value = { ...userFillGaps.value, [String(gapIndex)]: value }
}

/**
 * Gathers the questions of every chosen catalogue and starts.
 *
 * <p>Catalogues that hold no training questions are not a fault: the reader picked them and can
 * pick others, so that is shown plainly and no report is offered for it.
 */
async function startTraining() {
  if (selectedCatalogIds.value.size === 0) return
  loading.value = true
  failure.value = null
  noQuestions.value = false
  try {
    const allQuestions: QuizQuestion[] = []
    for (const catalogId of selectedCatalogIds.value) {
      const qs = await quiz.getTrainingQuestions(catalogId)
      allQuestions.push(...qs)
    }
    if (allQuestions.length === 0) {
      noQuestions.value = true
      loading.value = false
      return
    }
    const shuffled = shuffle(allQuestions)
    questions.value = shuffled
    currentIndex.value = 0
    resetUserInput()
    const first = shuffled[0]
    if (first) initQuestionState(first)
    phase.value = 'training'
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    loading.value = false
  }
}

function revealAndNext() {
  if (!showAnswer.value) {
    showAnswer.value = true
  } else {
    if (currentIndex.value < questions.value.length - 1) {
      currentIndex.value++
      resetUserInput()
      const next = questions.value[currentIndex.value]
      if (next) initQuestionState(next)
    } else {
      phase.value = 'finished'
    }
  }
}

function toggleMcOption(idx: number) {
  if (showAnswer.value) return
  const next = new Set(userMcSelections.value)
  if (next.has(idx)) next.delete(idx)
  else next.add(idx)
  userMcSelections.value = next
}

function restart() {
  phase.value = 'select'
  questions.value = []
  currentIndex.value = 0
  resetUserInput()
  selectedCatalogIds.value = new Set()
}

</script>

<template>
  <ViewContent :title="t('pages.quiz-training.title')" :subtitle="t('pages.quiz-training.subtitle')">
    <div class="space-y-6 max-w-3xl">
      <Spinner v-if="loading" size="lg" />
      <FailureAlert v-if="noQuestions" :message="t('quiz.training.noQuestions')" expected/>
      <FailureAlert v-else :failure="failure"/>

      <TrainingCatalogSelect
        v-if="phase === 'select' && !loading"
        :catalogs="catalogs"
        :selected-catalog-ids="selectedCatalogIds"
        @toggle="toggleCatalog"
        @start="startTraining"
      />

      <TrainingActiveSession
        v-if="phase === 'training' && !loading && currentQuestion"
        v-model:user-answer="userAnswer"
        v-model:user-tf-answer="userTfAnswer"
        :current-question="currentQuestion"
        :current-index="currentIndex"
        :questions-total="questions.length"
        :progress="progress"
        :progress-percent="progressPercent"
        :show-answer="showAnswer"
        :user-mc-selections="userMcSelections"
        :user-order-items="userOrderItems"
        :user-connect-pairs="userConnectPairs"
        :user-fill-gaps="userFillGaps"
        :mc-display-order="mcDisplayOrder"
        :connect-right-order="connectRightOrder"
        :connect-left-order="connectLeftOrder"
        @toggle-mc-option="toggleMcOption"
        @reorder-items="reorderItems"
        @set-connect-pair="setConnectPair"
        @set-fill-gap="setFillGap"
        @reveal-and-next="revealAndNext"
      />

      <TrainingFinished v-if="phase === 'finished'" @restart="restart" />
    </div>
  </ViewContent>
</template>
