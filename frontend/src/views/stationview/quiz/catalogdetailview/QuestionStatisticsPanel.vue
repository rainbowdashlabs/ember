/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import QuestionShareBadge from '@/components/quiz/QuestionShareBadge.vue'
import { QuizQuestionType, type QuizQuestion } from '@/api/generated/schema'
import { measuredShare, NEARLY_ALWAYS_RIGHT, unpickedWrongOptions, useQuestionStatistics } from '@/components/quiz/questionStatistics'
import { formatDate } from '@/util/format'
import CountBar from './questionstatisticspanel/CountBar.vue'

/**
 * How one question fared since its content last changed: in tests, what share of its points was reached, what was
 * chosen and what was written wrong; in training, how often it was known. A wrong option nobody picks and a question
 * nearly everybody gets right are marked, since both say the question asks too little.
 */
const props = defineProps<{
  question: QuizQuestion
}>()

const { t } = useI18n()

const statistics = useQuestionStatistics(() => props.question.id)
const trainingTotal = computed(() => {
  const training = statistics.value?.training
  return training ? training.right + training.partly + training.wrong : 0
})
const hasAny = computed(() => (statistics.value?.answers ?? 0) > 0 || trainingTotal.value > 0)
const nearlyAlwaysRight = computed(() => (measuredShare(statistics.value) ?? 0) >= NEARLY_ALWAYS_RIGHT)
const unpicked = computed(() => unpickedWrongOptions(props.question, statistics.value))

const choices = computed(() => {
  const counted = statistics.value?.choices ?? []
  const countOf = (choice: string) => counted.find(entry => entry.choice === choice)?.count ?? 0
  if (props.question.quizQuestionType === QuizQuestionType.TRUE_FALSE) {
    return [true, false].map(value => ({label: t(`quiz.statistics.${value}`), count: countOf(String(value)), marked: false}))
  }
  if (props.question.quizQuestionType !== QuizQuestionType.MULTIPLE_CHOICE) return []
  const options = (props.question.config as {options?: {text: string; correct: boolean}[]}).options ?? []
  return options.map((option, index) => ({
    label: option.correct ? `✓ ${option.text}` : option.text,
    count: countOf(String(index)),
    marked: unpicked.value.includes(option.text),
  }))
})
</script>

<template>
  <section v-if="statistics && hasAny" class="mt-3 space-y-3 rounded-theme border border-(--border) p-3" data-testid="question-statistics">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <span class="text-sm font-medium">{{ t('quiz.statistics.title') }}</span>
      <MutedText v-if="statistics.since" size="sm">{{ t('quiz.statistics.since', {date: formatDate(statistics.since)}) }}</MutedText>
    </div>

    <div v-if="statistics.answers > 0" class="space-y-2">
      <div class="flex flex-wrap items-center gap-2 text-sm">
        <span>{{ t('quiz.statistics.answers', {count: statistics.answers}) }}</span>
        <QuestionShareBadge :question-id="question.id" />
        <span v-if="nearlyAlwaysRight" class="text-xs text-info" data-testid="question-statistics-easy">{{ t('quiz.statistics.nearlyAlwaysRight') }}</span>
      </div>
      <CountBar v-for="(choice, index) in choices" :key="index" :label="choice.label" :count="choice.count" :total="statistics.answers" colour="bg-primary" :marked="choice.marked" />
      <MutedText v-if="unpicked.length > 0" tag="p" size="sm" data-testid="question-statistics-unpicked">{{ t('quiz.statistics.unpicked') }}</MutedText>
      <ul v-if="statistics.wrongEntries.length > 0" class="space-y-0.5 text-sm" data-testid="question-statistics-wrong">
        <li v-for="(entry, index) in statistics.wrongEntries" :key="index">
          <span class="text-(--text-muted)">{{ question.quizQuestionType === QuizQuestionType.CONNECT ? entry.slot : t('quiz.statistics.gap', {number: entry.slot}) }}:</span>
          {{ entry.text }} × {{ entry.count }}
        </li>
      </ul>
    </div>

    <div v-if="trainingTotal > 0" class="space-y-1" data-testid="question-statistics-training">
      <MutedText tag="p" size="sm">{{ t('quiz.statistics.training') }}</MutedText>
      <CountBar :label="t('quiz.training.outcome.RIGHT')" :count="statistics.training.right" :total="trainingTotal" colour="bg-success" />
      <CountBar :label="t('quiz.training.outcome.PARTLY')" :count="statistics.training.partly" :total="trainingTotal" colour="bg-info" />
      <CountBar :label="t('quiz.training.outcome.WRONG')" :count="statistics.training.wrong" :total="trainingTotal" colour="bg-error" />
    </div>
  </section>
</template>
