/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import PageHeader from '@/components/typography/PageHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import QuestionExplanation from '@/components/quiz/QuestionExplanation.vue'
import LiveQuizTiles from '@/components/quiz/live/LiveQuizTiles.vue'
import { liveTiles } from '@/components/quiz/live/liveTiles'
import ReadonlyQuestionAnswers from '../catalogdetailview/ReadonlyQuestionAnswers.vue'
import LiveQuizRanking from './LiveQuizRanking.vue'
import LiveQuizOutcomeBar from './LiveQuizOutcomeBar.vue'
import type { LiveQuizHostState, QuizQuestion } from '@/api/generated/schema'

/**
 * A revealed question of a live quiz on the projector: the right answer, a bar per answer with how many picked it
 * where the type has tiles, how many were right, partly right or wrong, the explanation, and the top five.
 */
const props = defineProps<{
  state: LiveQuizHostState
  question: QuizQuestion
}>()

const TOP = 5

const { t } = useI18n()

const tiles = computed(() => liveTiles(
  props.question.quizQuestionType,
  props.question.config,
  props.state.order?.indices ?? [],
  [t('quiz.live.true'), t('quiz.live.false')],
))
const top = computed(() => props.state.ranking.slice(0, TOP))
</script>

<template>
  <div class="flex flex-col gap-6" data-testid="live-reveal">
    <PageHeader>{{ question.title }}</PageHeader>
    <LiveQuizTiles v-if="tiles.length > 0" :tiles="tiles" :counts="state.reveal?.choices" revealed/>
    <ReadonlyQuestionAnswers v-else :question="question" show-pictures/>
    <LiveQuizOutcomeBar v-if="state.reveal" :reveal="state.reveal"/>
    <QuestionExplanation :explanation="question.explanation"/>
    <SubHeader>{{ t('quiz.live.host.top') }}</SubHeader>
    <LiveQuizRanking :standings="top"/>
  </div>
</template>
