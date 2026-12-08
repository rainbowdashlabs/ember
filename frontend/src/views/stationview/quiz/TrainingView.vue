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
import {isQuizQuestionOf, NO_TRAINING_FILTER, type TrainingFilter, type TrainingMode} from '@/api/quiz'
import {SELF_GRADED, trainingAnswer} from './trainingview/trainingAnswer'
import {emptyLabelAnswer, type LabelAnswer} from '@/components/quiz/questioncard/questioninputcard/imagelabelinput/imageLabel'
import {emptyMatchAnswer, type MatchAnswer} from '@/components/quiz/questioncard/questioninputcard/imagematchinput/imageMatch'
import {QuizQuestionType, type CatalogProgress, type QuizCatalog, type QuizQuestion, type TrainingVerdict} from '@/api/generated/schema'
import { quiz } from '@/api'
import { useConfigPanel } from '@/composables/useConfigPanel'
import { moveWithin } from '@/util/reorder'
import { describeFailure, type Failure } from '@/util/failure'
import { sessionScore } from './trainingview/trainingScore'

const { t } = useI18n()

const phase = ref<'select' | 'training' | 'finished'>('select')

/** The chosen catalogues hold nothing to practise on. The reader's own pick, so no fault of ours. */
const noQuestions = ref(false)
const { config: catalogs, loading, failure } = useConfigPanel<QuizCatalog[]>({
  initial: [],
  fetch: () => quiz.listTrainingCatalogs(),
})
const selectedCatalogIds = ref<Set<number>>(new Set())
const mode = ref<TrainingMode>('DUE')
const filter = ref<TrainingFilter>({...NO_TRAINING_FILTER})
const { config: progressByCatalog, reload: reloadProgress } = useConfigPanel<CatalogProgress[]>({
  initial: [],
  fetch: () => quiz.getTrainingProgress(),
})
const userImageLabel = ref<LabelAnswer>(emptyLabelAnswer())
const userImageMatch = ref<MatchAnswer>(emptyMatchAnswer())
/** How the current answer went, once the server graded it or the learner said whether they knew it. */
const verdict = ref<TrainingVerdict | null>(null)
/** How every answer of this session went, for the summary at the end. */
const verdicts = ref<TrainingVerdict[]>([])
const gradingFailure = ref<Failure | null>(null)
/** The session's points and its run of right answers. */
const score = computed(() => sessionScore(verdicts.value))
/** An answer is on its way to be graded, so the buttons that send one wait for it. */
const judging = ref(false)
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
  verdict.value = null
  gradingFailure.value = null
  userImageLabel.value = emptyLabelAnswer()
  userImageMatch.value = emptyMatchAnswer()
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
      const qs = await quiz.getTrainingQuestions(catalogId, mode.value, filter.value)
      allQuestions.push(...qs)
    }
    if (allQuestions.length === 0) {
      noQuestions.value = true
      loading.value = false
      return
    }
    const shuffled = mode.value === 'DUE' ? allQuestions : shuffle(allQuestions)
    verdicts.value = []
    visits.clear()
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

const selfGraded = computed(() => !!currentQuestion.value && SELF_GRADED.has(currentQuestion.value.quizQuestionType))

/**
 * Sends the answer to be graded and keeps how it went. Training carries on when grading fails: the learner sees
 * the solution all the same, only the memory misses this answer.
 */
async function grade(known: boolean | null) {
  const question = currentQuestion.value
  if (!question) return
  try {
    const answer = trainingAnswer(question.quizQuestionType, {
      text: userAnswer.value,
      trueFalse: userTfAnswer.value,
      mcSelections: userMcSelections.value,
      order: userOrderItems.value,
      pairs: userConnectPairs.value,
      gaps: userFillGaps.value,
      imageLabel: userImageLabel.value,
      imageMatch: userImageMatch.value,
    })
    const result = await quiz.answerInTraining(question.id, {answer, known})
    verdict.value = result
    verdicts.value = [...verdicts.value, result]
  } catch (e) {
    gradingFailure.value = describeFailure(e, t)
  }
}

/** The learner says whether they knew the answer of a question the server cannot grade, then moves on. */
async function judgeOwnAnswer(known: boolean) {
  if (judging.value) return
  judging.value = true
  try {
    await grade(known)
    await revealAndNext()
  } finally {
    judging.value = false
  }
}

/** Everything the learner did on one question, kept so going back shows it as it was left. */
interface QuestionVisit {
  showAnswer: boolean
  verdict: TrainingVerdict | null
  answer: string
  mcSelections: Set<number>
  tfAnswer: boolean | null
  orderItems: number[]
  connectPairs: Record<string, string>
  fillGaps: Record<string, string>
  imageLabel: LabelAnswer
  imageMatch: MatchAnswer
  mcOrder: number[]
  connectRight: number[]
  connectLeft: number[]
}

/** The questions of this session already visited, by their place in it. */
const visits = new Map<number, QuestionVisit>()

function rememberVisit() {
  visits.set(currentIndex.value, {
    showAnswer: showAnswer.value,
    verdict: verdict.value,
    answer: userAnswer.value,
    mcSelections: userMcSelections.value,
    tfAnswer: userTfAnswer.value,
    orderItems: userOrderItems.value,
    connectPairs: userConnectPairs.value,
    fillGaps: userFillGaps.value,
    imageLabel: userImageLabel.value,
    imageMatch: userImageMatch.value,
    mcOrder: mcDisplayOrder.value,
    connectRight: connectRightOrder.value,
    connectLeft: connectLeftOrder.value,
  })
}

function restoreVisit(visit: QuestionVisit) {
  showAnswer.value = visit.showAnswer
  verdict.value = visit.verdict
  userAnswer.value = visit.answer
  userMcSelections.value = visit.mcSelections
  userTfAnswer.value = visit.tfAnswer
  userOrderItems.value = visit.orderItems
  userConnectPairs.value = visit.connectPairs
  userFillGaps.value = visit.fillGaps
  userImageLabel.value = visit.imageLabel
  userImageMatch.value = visit.imageMatch
  mcDisplayOrder.value = visit.mcOrder
  connectRightOrder.value = visit.connectRight
  connectLeftOrder.value = visit.connectLeft
}

/**
 * Moves to another question of the session. A question visited before comes back as it was left, its
 * solution still shown once it was revealed, so it is never graded twice; a new one starts afresh.
 */
function goTo(index: number) {
  rememberVisit()
  currentIndex.value = index
  resetUserInput()
  const visit = visits.get(index)
  if (visit) {
    restoreVisit(visit)
    return
  }
  const question = questions.value[index]
  if (question) initQuestionState(question)
}

/** Moves on, or ends the session after its last question. */
function advance() {
  if (currentIndex.value < questions.value.length - 1) goTo(currentIndex.value + 1)
  else phase.value = 'finished'
}

async function revealAndNext() {
  if (showAnswer.value) {
    advance()
    return
  }
  showAnswer.value = true
  if (!selfGraded.value) await grade(null)
}

/** Leaves the question unanswered and ungraded, so its box stays as it was. */
function skip() {
  if (!showAnswer.value) advance()
}

function previous() {
  if (currentIndex.value > 0) goTo(currentIndex.value - 1)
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
  verdicts.value = []
  visits.clear()
  void reloadProgress()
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
      <FailureAlert v-if="noQuestions" :message="t(`quiz.training.nothing.${mode}`)" expected/>
      <FailureAlert v-else :failure="failure"/>

      <TrainingCatalogSelect
        v-if="phase === 'select' && !loading"
        v-model:mode="mode"
        v-model:filter="filter"
        chooses-mode
        :catalogs="catalogs"
        :progress="progressByCatalog"
        :selected-catalog-ids="selectedCatalogIds"
        @toggle="toggleCatalog"
        @start="startTraining"
      />

      <TrainingActiveSession
        v-if="phase === 'training' && !loading && currentQuestion"
        v-model:user-answer="userAnswer"
        v-model:user-tf-answer="userTfAnswer"
        v-model:user-image-label="userImageLabel"
        v-model:user-image-match="userImageMatch"
        :current-question="currentQuestion"
        :grading="{verdict, failure: gradingFailure, selfGraded, judging}"
        :score="score"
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
        @judge="judgeOwnAnswer"
        @skip="skip" @previous="previous"
      />

      <TrainingFinished v-if="phase === 'finished'" :verdicts="verdicts" @restart="restart" />
    </div>
  </ViewContent>
</template>
