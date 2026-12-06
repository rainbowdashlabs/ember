/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, type Ref } from 'vue'
import {QuizQuestionType, type QuestionOrder, type QuizQuestionRead, type QuizTestAttemptQuestion} from '@/api/generated/schema'
import { inAttemptOrder, indexOrder, orderOf } from '@/components/quiz/attemptOrder'

/**
 * Derives how the options of the current question are presented, in the order the server shuffled
 * them for this attempt: the choices, the right-hand side of a pairing, and the terms and pictures of
 * a picture question. Where the attempt gives no fitting order, the configured order is shown.
 */
export function useQuizQuestionOptions(
    currentQuestion: Ref<QuizTestAttemptQuestion | null>,
    currentQuestionDetail: Ref<QuizQuestionRead | null>,
    orders: Ref<readonly QuestionOrder[]>,
) {
  const currentOrder = computed(() =>
    currentQuestion.value ? orderOf(orders.value, currentQuestion.value.questionId) : null)

  const currentConfig = computed<Record<string, unknown>>(() => {
    const detail = currentQuestionDetail.value
    if (!detail) return {}
    return inAttemptOrder(detail.quizQuestionType, detail.config, currentOrder.value)
  })

  const mcDisplayOrder = computed<number[]>(() => {
    if (!currentQuestion.value || !currentQuestionDetail.value) return []
    if (currentQuestionDetail.value.quizQuestionType !== QuizQuestionType.MULTIPLE_CHOICE) return []
    const opts = currentConfig.value.options
    return indexOrder(currentOrder.value?.indices, Array.isArray(opts) ? opts.length : 0)
  })

  const connectLeftItems = computed<string[]>(() => {
    const cfg = currentConfig.value
    if (cfg.leftItems) return cfg.leftItems as string[]
    if (cfg.pairs) return (cfg.pairs as { left: string; right: string }[]).map(p => p.left)
    return []
  })

  const connectRightItemsRaw = computed<string[]>(() => {
    const cfg = currentConfig.value
    if (cfg.rightItems) return cfg.rightItems as string[]
    if (cfg.pairs) return (cfg.pairs as { left: string; right: string }[]).map(p => p.right)
    return []
  })

  const connectRightItems = computed<string[]>(() => {
    const raw = connectRightItemsRaw.value
    return indexOrder(currentOrder.value?.indices, raw.length).map(i => raw[i] as string)
  })

  /** The config places of the left entries of a matching question in the attempt's order. */
  const connectLeftOrder = computed<number[]>(() => currentOrder.value?.left ?? [])

  return {
    currentConfig,
    mcDisplayOrder,
    connectLeftItems,
    connectLeftOrder,
    connectRightItems,
  }
}
