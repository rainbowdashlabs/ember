/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {inDifficultyBand} from '@/components/quiz/difficultySpreadCounts'
import { computed, ref, type Ref } from 'vue'
import {QuizQuestionSource, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'

/**
 * Owns what the question list currently shows and which of its rows are ticked:
 * the type and category filters plus the batch selection derived from them.
 */
export function useQuestionListState(
    questions: Ref<QuizQuestion[]>,
    typeLabel: (type: QuizQuestionType) => string,
) {
  const filterType = ref<string>('')
  const filterCategory = ref<string>('')
  const filterSource = ref<string>('')
  const filterDifficulty = ref<string>('')

  const filteredQuestions = computed(() => {
    return questions.value.filter(q => {
      if (filterType.value && q.quizQuestionType !== filterType.value) return false
      if (filterSource.value && q.source !== filterSource.value) return false
      if (!inDifficultyBand(q.difficulty, filterDifficulty.value)) return false
      if (filterCategory.value === 'none' && q.categoryId !== null) return false
      if (filterCategory.value && filterCategory.value !== 'none' && q.categoryId !== Number(filterCategory.value)) return false
      return true
    })
  })

  const questionTypeOptions = computed(() => {
    const types = new Set(questions.value.map(q => q.quizQuestionType))
    return [...types].map(type => ({value: type as string, label: typeLabel(type)}))
  })

  const selectedIds = ref(new Set<number>())

  function toggleSelect(id: number) {
    const s = new Set(selectedIds.value)
    if (s.has(id)) s.delete(id); else s.add(id)
    selectedIds.value = s
  }

  function selectAll() {
    selectedIds.value = new Set(filteredQuestions.value.map(q => q.id))
  }

  function deselectAll() {
    selectedIds.value = new Set()
  }

  const selectedQuestions = computed(() => questions.value.filter(q => selectedIds.value.has(q.id)))
  const hasSelection = computed(() => selectedIds.value.size > 0)
  const selectedHasMc = computed(() => selectedQuestions.value.some(q => q.quizQuestionType === QuizQuestionType.MULTIPLE_CHOICE))
  const selectedHasUncheckedAi = computed(() => selectedQuestions.value.some(q => q.source === QuizQuestionSource.AI_GENERATED))

  return {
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
  }
}
