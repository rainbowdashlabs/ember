/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onMounted, ref, toRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useConfirmAction } from '@/composables/useConfirmAction'
import { useAsyncAction } from '@/composables/useAsyncAction'
import ReadonlyQuestionList from './ReadonlyQuestionList.vue'
import QuestionCard from './QuestionCard.vue'
import QuestionInlineEditor from './QuestionInlineEditor.vue'
import QuestionSectionToolbar from './questionsection/QuestionSectionToolbar.vue'
import QuestionFilterBar from './questionsection/QuestionFilterBar.vue'
import QuestionBatchBar from './questionsection/QuestionBatchBar.vue'
import { useQuestionForm } from './questionsection/useQuestionForm'
import { useQuestionListState } from './questionsection/useQuestionListState'
import { useSingleQuestionAi } from './questionsection/useSingleQuestionAi'
import EmptyState from '@/components/feedback/EmptyState.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Alert from '@/components/feedback/Alert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import BatchActionModal from './BatchActionModal.vue'
import ConvertQuestionDialog from './ConvertQuestionDialog.vue'
import RegenerateQuestionDialog from './RegenerateQuestionDialog.vue'
import RegenerateBatchDialog from './RegenerateBatchDialog.vue'
import AiBatchDialog from './AiBatchDialog.vue'
import ExplainBatchDialog from './ExplainBatchDialog.vue'
import MoveQuestionsDialog from './MoveQuestionsDialog.vue'
import RegenerationReviewDialog from './RegenerationReviewDialog.vue'
import { useRegenerationReview } from './questionsection/useRegenerationReview'
import type { ReviewedProposal } from './regenerationreview/regenerationReview'
import type { QuestionAiAction } from '@/components/quiz/questionAiAction'
import { useQuizCatalogDifficulty } from '@/components/quiz/quizCatalogScope'
import { singleLevel } from '@/components/quiz/difficultyRange'
import { provideAiEditMark } from '@/components/quiz/aiEditScope'
import type { QuizCategory, QuizQuestion, QuizQuestionReport } from '@/api/generated/schema'
import { quiz } from '@/api'
import { AI_WRITTEN_TYPES } from '@/components/quiz/aiWrittenTypes'
import { getItem, setItem } from '@/api/storage'
import type { Failure } from '@/util/failure'

const props = defineProps<{
  catalogId: number
  questions: QuizQuestion[]
  reports: QuizQuestionReport[]
  categories: QuizCategory[]
  isFederated: boolean
  readonly?: boolean
}>()

/** The open notes on one question, so each card carries only what was written about it. */
function reportsFor(questionId: number): QuizQuestionReport[] {
  return props.reports.filter(report => report.questionId === questionId)
}

const emit = defineEmits<{
  updated: []
  error: [failure: Failure]
  startLive: [questions: QuizQuestion[]]
}>()

const { t } = useI18n()

const catalogDifficultyRange = useQuizCatalogDifficulty()
const catalogDifficulty = computed(() => singleLevel(catalogDifficultyRange.value))

const {
  expandedQuestion,
  questionTitle,
  questionDescription,
  questionType,
  questionCategoryId,
  questionPoints,
  questionAutoPoints,
  questionImagePreview,
  questionAuthImageSrc,
  questionHasImage,
  questionConfig,
  questionSource,
  questionDifficulty,
  questionExplanation,
  expandWithExplanation,
  questionExists,
  questionDirty,
  questionConverted,
  questionAiEdited,
  questionRewrittenFrom,
  expandConvertedQuestion,
  expandRegeneratedQuestion,
  expandNewQuestion,
  expandEditQuestion,
  onQuestionTypeChange,
  collapseQuestion,
  onImageSelected,
  removeImage,
  saveQuestion,
} = useQuestionForm(toRef(props, 'catalogId'), () => emit('updated'), refused => emit('error', refused), catalogDifficulty)
provideAiEditMark(() => {
  questionAiEdited.value = true
})

const {
  filterType,
  filterCategory,
  filterSource,
  filterDifficulty,
  filteredQuestions,
  questionTypeOptions,
  selectedIds,
  toggleSelect,
  selectAll,
  deselectAll,
  selectedQuestions,
  hasSelection,
  selectedHasMc,
  selectedHasUncheckedAi,
} = useQuestionListState(toRef(props, 'questions'), type => t(`quiz.questionTypes.${type}`))

const {
  show: showDiscardModal,
  request: requestDiscard,
  confirm: discardChanges,
} = useConfirmAction<() => void>({
  onConfirm: async leave => leave(),
  onSuccess: () => emit('updated'),
})

/**
 * Leaves the open editor the way asked, after asking first where it holds changes not yet saved.
 *
 * <p>Discarding reads the catalog again, because removing the picture of a stored question takes effect
 * at once and is not undone by discarding.
 */
function leaveEditor(leave: () => void) {
  if (questionDirty.value) requestDiscard(leave)
  else leave()
}

const SHOW_ANSWERS_STORAGE_KEY = 'quizCatalog.showAnswers'
const showAnswers = ref(true)

onMounted(() => {
  showAnswers.value = getItem(SHOW_ANSWERS_STORAGE_KEY) !== 'false'
})

watch(showAnswers, shown => setItem(SHOW_ANSWERS_STORAGE_KEY, String(shown)))

const showConvertDialog = ref(false)
const convertingQuestion = ref<QuizQuestion | null>(null)

/** Asks which type a question is to become, once the open editor has nothing left unsaved. */
function openConversion(question: QuizQuestion) {
  leaveEditor(() => {
    convertingQuestion.value = question
    showConvertDialog.value = true
  })
}

const showRegenerateDialog = ref(false)
const regeneratingQuestion = ref<QuizQuestion | null>(null)
const regeneratingNote = ref('')
const regeneratingReports = ref<number[]>([])

/** Asks what the AI is to correct when it writes a question again, once the open editor has nothing left unsaved. */
function openRegeneration(question: QuizQuestion) {
  leaveEditor(() => {
    regeneratingQuestion.value = question
    regeneratingNote.value = ''
    regeneratingReports.value = []
    showRegenerateDialog.value = true
  })
}

/** Writes a reported question again with the report's note as the correction; saving it closes the report. */
function regenerateFromReport(question: QuizQuestion, report: QuizQuestionReport) {
  leaveEditor(() => {
    regeneratingQuestion.value = question
    regeneratingNote.value = report.note
    regeneratingReports.value = [report.id]
    showRegenerateDialog.value = true
  })
}

const reportedQuestions = computed(() => props.questions.filter(question => reportsFor(question.id).length > 0))
const batchQuestions = ref<QuizQuestion[]>([])
const batchNotes = ref<Record<number, string> | undefined>(undefined)
const batchReports = ref<Map<number, number[]>>(new Map())

/** The selected questions an AI can read, leaving out those built around a picture, as the menu of one question does. */
const aiSelection = computed(() => selectedQuestions.value.filter(question => AI_WRITTEN_TYPES.includes(question.quizQuestionType)))
const picturesLeftOut = computed(() => selectedQuestions.value.length - aiSelection.value.length)
const batchLeftOut = ref(0)

function openBatchRegeneration(given: QuizQuestion[], fromReports: boolean) {
  const questions = given.filter(question => AI_WRITTEN_TYPES.includes(question.quizQuestionType))
  batchLeftOut.value = given.length - questions.length
  batchQuestions.value = questions
  batchNotes.value = fromReports
    ? Object.fromEntries(questions.map(question => [question.id, reportsFor(question.id).map(report => report.note).join('\n')]))
    : undefined
  batchReports.value = fromReports
    ? new Map(questions.map(question => [question.id, reportsFor(question.id).map(report => report.id)]))
    : new Map()
  showRegenerateBatch.value = true
}

const {askAbout, draftExplanation} = useSingleQuestionAi({
  onUpdated: () => emit('updated'),
  onFailed: failure => emit('error', failure),
  onExplanation: ({question, explanation}) => {
    if (expandedQuestion.value === question.id) expandWithExplanation(question, explanation)
    else leaveEditor(() => expandWithExplanation(question, explanation))
  },
})

function onAiAction(question: QuizQuestion, action: QuestionAiAction) {
  if (action === 'convert') openConversion(question)
  else if (action === 'check' || action === 'rate') void askAbout(question, action)
  else if (action === 'explain') void draftExplanation(question)
  else openRegeneration(question)
}

const showAiBatch = ref(false)
const aiBatchMode = ref<'check' | 'rate'>('check')
const showExplainBatch = ref(false)
const showMove = ref(false)
const moveMode = ref<'move' | 'copy'>('move')

const deleteFailure = ref<Failure | null>(null)

const {
  show: showDeleteQuestionModal,
  request: confirmDeleteQuestion,
  confirm: deleteQuestion,
} = useConfirmAction<QuizQuestion>({
  onConfirm: q => quiz.deleteQuestion(q.id),
  onSuccess: q => {
    if (expandedQuestion.value === q.id) expandedQuestion.value = null
    emit('updated')
  },
  failure: deleteFailure,
})

watch(deleteFailure, refused => {
  if (!refused) return
  deleteFailure.value = null
  emit('error', refused)
})

function getCategoryName(catId: number | null): string {
  if (!catId) return t('quiz.questions.noCategory')
  const cat = props.categories.find(c => c.id === catId)
  return cat ? cat.name : t('quiz.questions.noCategory')
}

const showBatchModal = ref(false)
const batchAction = ref('')

const {failure: verifyFailure, run: runVerify} = useAsyncAction(async () => {
  await quiz.verifyQuestions(props.catalogId, selectedQuestions.value.map(question => question.id))
  emit('updated')
  return true
})

/** Marks the selected AI questions as checked at once; there is nothing to ask for first. */
async function verifySelected() {
  const verified = await runVerify()
  if (!verified && verifyFailure.value) emit('error', verifyFailure.value)
}

const showRegenerateBatch = ref(false)
const review = useRegenerationReview(toRef(props, 'questions'), () => emit('updated'), t('quiz.regenerate.gone'), catalogDifficulty)
const {items: reviewItems, failures: reviewFailures, showReview, saving: reviewSaving} = review

/** Takes the accepted proposals; a proposal that could not be saved stays in the review and the refusal shows. */
async function applyReview() {
  const applied = await review.apply()
  if (!applied && review.failure.value) emit('error', review.failure.value)
}

/** Opens one proposal of the review in the editor, once the open editor has nothing left unsaved. */
function editReviewed(item: ReviewedProposal) {
  leaveEditor(() => {
    const current = review.takeOut(item)
    if (current) expandRegeneratedQuestion(current.question, current.proposal)
  })
}

function openBatchAction(action: string) {
  if (action === 'verify') {
    void verifySelected()
    return
  }
  if (action === 'regenerate') {
    openBatchRegeneration(selectedQuestions.value, false)
    return
  }
  if (action === 'explain') {
    showExplainBatch.value = true
    return
  }
  if (action === 'move' || action === 'copy') {
    moveMode.value = action
    showMove.value = true
    return
  }
  if (action === 'check' || action === 'rate') {
    if (!showAiBatch.value) aiBatchMode.value = action
    showAiBatch.value = true
    return
  }
  batchAction.value = action
  showBatchModal.value = true
}

function onBatchDone() {
  emit('updated')
}
</script>

<template>
  <div v-if="!readonly" class="space-y-3">
    <QuestionSectionToolbar :catalog-id="catalogId" @create="leaveEditor(expandNewQuestion)" />

    <NeutralContainer v-if="expandedQuestion === 'new'">
      <QuestionInlineEditor
        v-model:title="questionTitle"
        v-model:description="questionDescription"
        v-model:category-id="questionCategoryId"
        v-model:points="questionPoints"
        v-model:auto-points="questionAutoPoints"
        v-model:config="questionConfig"
        v-model:source="questionSource"
        v-model:difficulty="questionDifficulty"
        v-model:explanation="questionExplanation"
        :is-editing="questionExists"
        :question-type="questionType"
        :image-preview="questionImagePreview"
        :auth-image-src="questionAuthImageSrc"
        :has-image="questionHasImage"
        :categories="categories"
        @update:question-type="onQuestionTypeChange"
        @select-image="onImageSelected"
        @remove-image="removeImage"
        @save="saveQuestion"
        @cancel="leaveEditor(collapseQuestion)"
      />
    </NeutralContainer>

    <QuestionFilterBar
      v-if="questions.length > 0"
      v-model:type="filterType"
      v-model:category="filterCategory"
      v-model:source="filterSource"
      v-model:difficulty="filterDifficulty"
      v-model:show-answers="showAnswers"
      :categories="categories"
      :type-options="questionTypeOptions"
      :filtered-count="filteredQuestions.length"
      :total-count="questions.length"
    />

    <Alert v-if="reportedQuestions.length > 0" variant="info" data-testid="reported-questions">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <span>{{ t('quiz.regenerate.reported', {count: reportedQuestions.length}) }}</span>
        <SecondaryButton compact :icon="['fas', 'rotate']" data-testid="reported-regenerate-all" @click="openBatchRegeneration(reportedQuestions, true)">
          {{ t('quiz.regenerate.allReported') }}
        </SecondaryButton>
      </div>
    </Alert>

    <Alert v-if="reviewItems.length > 0 && !showReview" variant="info" data-testid="regeneration-pending">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <span>{{ t('quiz.regenerate.pending', {count: reviewItems.length}) }}</span>
        <SecondaryButton compact data-testid="regeneration-pending-open" @click="showReview = true">{{ t('quiz.regenerate.reviewAction') }}</SecondaryButton>
      </div>
    </Alert>

    <QuestionBatchBar
      v-if="hasSelection"
      :selected-count="selectedIds.size"
      :has-multiple-choice="selectedHasMc"
      :has-unchecked-ai="selectedHasUncheckedAi"
      @start-live="emit('startLive', selectedQuestions)"
      @select-all="selectAll"
      @deselect-all="deselectAll"
      @action="openBatchAction"
    />

    <EmptyState v-if="questions.length === 0 && expandedQuestion !== 'new'" compact>{{ t('quiz.questions.noQuestions') }}</EmptyState>

    <div class="space-y-2">
      <QuestionCard
        v-for="q in filteredQuestions"
        :key="q.id"
        v-model:editor-title="questionTitle"
        v-model:editor-description="questionDescription"
        v-model:editor-category-id="questionCategoryId"
        v-model:editor-points="questionPoints"
        v-model:editor-auto-points="questionAutoPoints"
        v-model:editor-config="questionConfig"
        v-model:editor-source="questionSource"
        v-model:editor-difficulty="questionDifficulty"
        v-model:editor-explanation="questionExplanation"
        :question="q"
        :expanded="expandedQuestion === q.id"
        :show-answers="showAnswers"
        :selected="selectedIds.has(q.id)"
        :reports="reportsFor(q.id)"
        :category-name="getCategoryName(q.categoryId)"
        :categories="categories"
        :editor-question-type="questionType"
        :editor-image-preview="questionImagePreview"
        :editor-auth-image-src="questionAuthImageSrc"
        :editor-has-image="questionHasImage"
        :editor-converted="questionConverted"
        :editor-rewritten-from="questionRewrittenFrom"
        @toggle-select="toggleSelect(q.id)"
        @edit="leaveEditor(() => expandEditQuestion(q))"
        @ai="action => onAiAction(q, action)"
        @regenerate-from-report="report => regenerateFromReport(q, report)"
        @delete="confirmDeleteQuestion(q)"
        @update:editor-question-type="onQuestionTypeChange"
        @select-image="onImageSelected"
        @remove-image="removeImage"
        @save="saveQuestion"
        @cancel="leaveEditor(collapseQuestion)"
        @report-acknowledged="emit('updated')"
        @report-error="(refused: Failure) => emit('error', refused)"
      />
    </div>
  </div>

  <ReadonlyQuestionList v-if="readonly" :questions="questions" :categories="categories" :show-pictures="!isFederated" />

  <ConfirmDeleteModal
      v-model="showDeleteQuestionModal"
      :title="t('common.delete')"
      :message="t('quiz.questions.deleteConfirm')"
      @confirm="deleteQuestion"
  />

  <ConfirmDeleteModal
      v-model="showDiscardModal"
      :title="t('quiz.questions.discardTitle')"
      :message="t('quiz.questions.discardMessage')"
      :confirm-label="t('quiz.questions.discardConfirm')"
      confirm-test-id="question-discard-confirm"
      @confirm="discardChanges"
  />

  <AiBatchDialog v-model:show="showAiBatch" :mode="aiBatchMode" :questions="aiSelection" :left-out="picturesLeftOut" @finished="emit('updated')" />
  <ExplainBatchDialog v-model:show="showExplainBatch" :questions="aiSelection" :left-out="picturesLeftOut" @saved="emit('updated')" />
  <MoveQuestionsDialog v-model:show="showMove" :mode="moveMode" :catalog-id="catalogId" :questions="selectedQuestions" @done="emit('updated')" />

  <RegenerateBatchDialog
      v-model:show="showRegenerateBatch"
      :questions="batchQuestions"
      :left-out="batchLeftOut"
      :notes="batchNotes"
      :report-ids="batchReports"
      @finished="(results, reportIds) => review.receive(results, reportIds)"
  />

  <RegenerationReviewDialog
      v-model:show="showReview"
      v-model:items="reviewItems"
      :failures="reviewFailures"
      :saving="reviewSaving"
      @apply="applyReview"
      @discard="review.discard"
      @edit="editReviewed"
  />

  <RegenerateQuestionDialog
      v-model:show="showRegenerateDialog"
      :question="regeneratingQuestion"
      :initial-note="regeneratingNote"
      @proposed="(question, proposal) => leaveEditor(() => expandRegeneratedQuestion(question, proposal, regeneratingReports))"
  />

  <ConvertQuestionDialog
      v-model:show="showConvertDialog"
      :question="convertingQuestion"
      @proposed="(question, proposal) => leaveEditor(() => expandConvertedQuestion(question, proposal))"
  />

  <BatchActionModal
      v-model:show="showBatchModal"
      :action="batchAction"
      :questions="selectedQuestions"
      :categories="categories"
      :catalog-id="catalogId"
      @done="onBatchDone"
      @error="emit('error', $event)"
  />
</template>
