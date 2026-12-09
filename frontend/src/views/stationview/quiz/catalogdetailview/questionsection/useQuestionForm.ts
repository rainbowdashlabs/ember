/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, nextTick, ref, type Ref } from 'vue'
import { useAsyncAction } from '@/composables/useAsyncAction'
import {QuizQuestionSource, QuizQuestionType, type ConvertedQuestion, type QuizQuestion, type RegeneratedQuestion} from '@/api/generated/schema'
import { ai, quiz } from '@/api'
import { defaultConfigFor } from './questionDefaultConfig'
import { useQuestionImage } from './useQuestionImage'
import { provideMatchPictures, useMatchPictures } from './useMatchPictures'
import type { Failure } from '@/util/failure'
import {takesTitle} from '@/components/quiz/questionTitle'

/**
 * Owns the inline question editor: which card is expanded, the draft values it
 * edits and the create or update round trip that closes it again.
 *
 * <p>A save the server refused is handed on described rather than as a bare signal that something
 * went wrong, so the section above can show which field it was refused over.
 *
 * <p>The pictures of a matching question are chosen in the editor but stored only once the question
 * exists, so they are uploaded right after it was created or updated, and the settings are written once
 * more with the keys they got. The waiting pictures are handed to the editor further down.
 *
 * <p>Once a new question has been created, the form edits that question: when a picture upload after
 * the create fails, saving again updates it rather than creating a second one, and its type is fixed
 * from then on, as for any question that exists.
 */
export function useQuestionForm(
    catalogId: Ref<number>,
    onUpdated: () => void,
    onSaveFailed: (failure: Failure) => void,
    catalogDifficulty: Ref<number | null> = ref(null),
) {
  const image = useQuestionImage()
  const matchPictures = useMatchPictures()
  provideMatchPictures(matchPictures)

  const expandedQuestion = ref<number | 'new' | null>(null)
  const editingQuestion = ref<QuizQuestion | null>(null)
  const questionTitle = ref('')
  const questionDescription = ref('')
  const questionType = ref<QuizQuestionType>(QuizQuestionType.MULTIPLE_CHOICE)
  const questionCategoryId = ref<number | null>(null)
  const questionPoints = ref(1)
  const questionAutoPoints = ref(true)
  const questionConfig = ref<Record<string, unknown>>({})
  const questionSource = ref<QuizQuestionSource>(QuizQuestionSource.HUMAN)
  const questionDifficulty = ref<number | null>(null)
  const questionExplanation = ref('')
  const questionExists = computed(() => editingQuestion.value !== null)
  const pristine = ref<string | null>(null)
  const questionConverted = ref(false)
  const questionAiEdited = ref(false)
  const questionRewrittenFrom = ref<QuizQuestion | null>(null)
  const questionResolvesReports = ref<number[]>([])
  const questionDirty = computed(() => expandedQuestion.value !== null
      && (questionConverted.value || pristine.value !== null && pristine.value !== editorState()))

  /** Everything the open editor holds that saving would write, as one comparable text. */
  function editorState(): string {
    return JSON.stringify([
      questionTitle.value,
      questionDescription.value,
      questionType.value,
      questionCategoryId.value,
      questionPoints.value,
      questionAutoPoints.value,
      questionConfig.value,
      questionSource.value,
      questionDifficulty.value,
      questionExplanation.value,
      image.hasImage.value,
      image.preview.value,
      Object.keys(matchPictures.pending.value).sort(),
    ])
  }

  /**
   * Remembers what the editor holds once it has opened. The config editors settle their config while they
   * mount, so the state is taken after that render and not when the question is loaded.
   */
  async function rememberPristine() {
    pristine.value = null
    await nextTick()
    pristine.value = editorState()
  }

  function expandNewQuestion() {
    if (expandedQuestion.value === 'new') {
      expandedQuestion.value = null
      return
    }
    editingQuestion.value = null
    questionTitle.value = ''
    questionDescription.value = ''
    questionType.value = QuizQuestionType.MULTIPLE_CHOICE
    questionCategoryId.value = null
    questionPoints.value = 1
    questionAutoPoints.value = true
    questionSource.value = QuizQuestionSource.HUMAN
    questionDifficulty.value = null
    questionExplanation.value = ''
    image.reset()
    matchPictures.reset()
    questionConfig.value = defaultConfigFor(QuizQuestionType.MULTIPLE_CHOICE)
    questionConverted.value = false
    questionAiEdited.value = false
    questionRewrittenFrom.value = null
    questionResolvesReports.value = []
    expandedQuestion.value = 'new'
    void rememberPristine()
  }

  function expandEditQuestion(q: QuizQuestion) {
    if (expandedQuestion.value === q.id) {
      expandedQuestion.value = null
      return
    }
    editingQuestion.value = q
    questionTitle.value = q.title
    questionDescription.value = q.description
    questionType.value = q.quizQuestionType
    questionCategoryId.value = q.categoryId
    questionPoints.value = q.points
    questionAutoPoints.value = q.autoPoints
    questionSource.value = q.source
    questionDifficulty.value = q.difficulty ?? null
    questionExplanation.value = q.explanation
    image.hydrate(q)
    matchPictures.reset()
    questionConfig.value = JSON.parse(JSON.stringify(q.config ?? defaultConfigFor(q.quizQuestionType)))
    questionConverted.value = false
    questionAiEdited.value = false
    questionRewrittenFrom.value = null
    questionResolvesReports.value = []
    expandedQuestion.value = q.id
    void rememberPristine()
  }

  /**
   * Opens a question with what an AI rewrote it as: the new type, text and answers, unsaved. It counts as
   * changed until it is saved, and saving it carries the mark that an AI wrote it, which also lets the type change.
   * Opening a question that is open already closes it, so an open one is let go of first.
   */
  function expandConvertedQuestion(q: QuizQuestion, proposal: ConvertedQuestion) {
    if (expandedQuestion.value === q.id) expandedQuestion.value = null
    expandEditQuestion(q)
    questionType.value = proposal.quizQuestionType
    questionTitle.value = proposal.title
    questionConfig.value = ai.generatedConfig(proposal.config)
    matchPictures.reset()
    questionConverted.value = true
  }

  /**
   * Opens a question with what an AI wrote it again as: the same type with new text and answers, unsaved, beside
   * the question as it was, so its changes can be marked. Saving it carries the mark that an AI wrote it.
   */
  function expandRegeneratedQuestion(q: QuizQuestion, proposal: RegeneratedQuestion, reportIds: number[] = []) {
    expandConvertedQuestion(q, {quizQuestionType: proposal.quizQuestionType, title: proposal.title, config: proposal.config})
    questionRewrittenFrom.value = q
    questionResolvesReports.value = reportIds
    questionDifficulty.value = proposal.difficulty ?? catalogDifficulty.value ?? q.difficulty ?? null
    if (proposal.explanation) questionExplanation.value = proposal.explanation
  }

  /**
   * Opens a question with an explanation an AI drafted for it, unsaved, so a person reads it before it is kept.
   * Opening a question that is open already keeps what its editor holds and only puts the draft in.
   */
  function expandWithExplanation(q: QuizQuestion, explanation: string) {
    if (expandedQuestion.value !== q.id) expandEditQuestion(q)
    questionExplanation.value = explanation
    questionAiEdited.value = true
  }

  function onQuestionTypeChange(val: QuizQuestionType) {
    questionType.value = val
    questionConfig.value = defaultConfigFor(val)
    matchPictures.reset()
  }

  function collapseQuestion() {
    expandedQuestion.value = null
    questionConverted.value = false
    questionAiEdited.value = false
    questionRewrittenFrom.value = null
    questionResolvesReports.value = []
  }

  /**
   * The source a save sends: a new question's own, and for a stored one only a change made in this editor, so a
   * question checked elsewhere while the editor was open keeps that mark.
   */
  function sourceToSend(): QuizQuestionSource | null {
    const stored = editingQuestion.value
    if (!stored) return questionSource.value
    return questionSource.value !== stored.source ? questionSource.value : null
  }

  /**
   * The level a save sends: none when the editor left it as it was loaded, so a rating made elsewhere while the
   * editor was open stays, and the level itself when it was changed; taking it away is sent as clearing it.
   */
  function difficultyToSend(): {difficulty: number | null; clearDifficulty: boolean | null} {
    const stored = editingQuestion.value
    if (stored && (stored.difficulty ?? null) === questionDifficulty.value) return {difficulty: null, clearDifficulty: null}
    if (questionDifficulty.value === null) return {difficulty: null, clearDifficulty: stored ? true : null}
    return {difficulty: questionDifficulty.value, clearDifficulty: null}
  }

  /**
   * The explanation a save sends: none when the editor left it as it was loaded, so one saved elsewhere while the
   * editor was open stays.
   */
  function explanationToSend(): string | null {
    const stored = editingQuestion.value
    const written = questionExplanation.value.trim()
    if (stored && stored.explanation === written) return null
    return written
  }

  function removeImage() {
    return image.remove(editingQuestion.value?.id ?? null)
  }

  async function storeMatchPictures(questionId: number, data: Record<string, unknown>) {
    if (questionType.value !== QuizQuestionType.IMAGE_MATCH) return
    if (await matchPictures.uploadPending(questionId, questionConfig)) {
      await quiz.updateQuestion(questionId, {...data, config: questionConfig.value})
    }
    await matchPictures.deleteUnused(questionId, questionConfig.value)
  }

  const {running: savingQuestion, failure: saveFailure, run: runSaveQuestion} = useAsyncAction(async () => {
    const data: Record<string, unknown> = {
      title: takesTitle(questionType.value) ? questionTitle.value.trim() : '',
      description: questionDescription.value.trim(),
      quizQuestionType: questionType.value,
      categoryId: questionCategoryId.value,
      points: questionPoints.value,
      autoPoints: questionAutoPoints.value,
      imageUrl: image.hasImage.value ? 'uploaded' : null,
      config: questionConfig.value,
      source: questionConverted.value ? null : sourceToSend(),
      rewrittenByAi: questionConverted.value || null,
      editedByAi: questionAiEdited.value || null,
      resolvesReports: questionResolvesReports.value.length > 0 ? questionResolvesReports.value : null,
      ...difficultyToSend(),
      explanation: explanationToSend(),
    }
    let questionId: number
    if (editingQuestion.value) {
      const updated = await quiz.updateQuestion(editingQuestion.value.id, data)
      questionId = updated.id
    } else {
      const created = await quiz.createQuestion(catalogId.value, data)
      editingQuestion.value = created
      questionId = created.id
    }
    await image.upload(questionId)
    await storeMatchPictures(questionId, data)
    expandedQuestion.value = null
    questionConverted.value = false
    questionAiEdited.value = false
    questionRewrittenFrom.value = null
    questionResolvesReports.value = []
    onUpdated()
    return true
  })

  async function saveQuestion() {
    if ((takesTitle(questionType.value) && !questionTitle.value.trim()) || savingQuestion.value) return
    const saved = await runSaveQuestion()
    if (!saved && saveFailure.value) onSaveFailed(saveFailure.value)
  }

  return {
    expandedQuestion,
    questionTitle,
    questionDescription,
    questionExplanation,
    expandWithExplanation,
    questionType,
    questionCategoryId,
    questionPoints,
    questionAutoPoints,
    questionImagePreview: image.preview,
    questionAuthImageSrc: image.authSrc,
    questionHasImage: image.hasImage,
    questionConfig,
    questionSource,
    questionDifficulty,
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
    onImageSelected: image.select,
    matchPictures,
    removeImage,
    saveQuestion,
  }
}
