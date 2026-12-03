/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { ref } from 'vue'
import { QuizQuestionType, type QuizQuestion } from '@/api/generated/schema'
import { quiz } from '@/api'

/**
 * The width a question's picture is fetched at for the editor. A thumbnail is enough beside the upload
 * field; a picture places are set on is drawn large, so it comes at the largest stored width.
 */
function editorPictureWidth(type: QuizQuestionType): number {
  return type === QuizQuestionType.IMAGE_LABEL ? 1024 : 300
}

/**
 * Owns the image attached to the question currently open in the editor: the
 * locally picked file, what the editor previews and the upload or removal.
 */
export function useQuestionImage() {
  const file = ref<File | null>(null)
  const preview = ref<string | null>(null)
  const authSrc = ref<string | null>(null)
  const hasImage = ref(false)

  function reset() {
    file.value = null
    preview.value = null
    authSrc.value = null
    hasImage.value = false
  }

  function hydrate(question: QuizQuestion) {
    file.value = null
    preview.value = null
    authSrc.value = question.imageUrl ? quiz.questionImageUrl(question.id, editorPictureWidth(question.quizQuestionType)) : null
    hasImage.value = !!question.imageUrl
  }

  function select(event: Event) {
    const input = event.target as HTMLInputElement
    const picked = input.files?.[0]
    if (!picked) return
    file.value = picked
    preview.value = URL.createObjectURL(picked)
    authSrc.value = null
    hasImage.value = true
  }

  async function remove(editingQuestionId: number | null) {
    if (editingQuestionId !== null && hasImage.value && !file.value) {
      try {
        await quiz.deleteQuestionImage(editingQuestionId)
      } catch {
        void 0
      }
    }
    reset()
  }

  /**
   * Stores the picked file for the question. Once stored, the file counts as the question's picture, so
   * saving again after a later step failed does not send it a second time.
   */
  async function upload(questionId: number) {
    if (file.value) {
      await quiz.uploadQuestionImage(questionId, file.value)
      file.value = null
    }
  }

  return {
    file,
    preview,
    authSrc,
    hasImage,
    reset,
    hydrate,
    select,
    remove,
    upload,
  }
}
