/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import AuthImage from '@/components/display/AuthImage.vue'
import PageHeader from '@/components/typography/PageHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LiveQuizTiles from '@/components/quiz/live/LiveQuizTiles.vue'
import LiveQuizCountdown from '@/components/quiz/live/LiveQuizCountdown.vue'
import { liveTiles } from '@/components/quiz/live/liveTiles'
import { questionImageUrl } from '@/api/quiz'
import type { LiveQuizHostState, QuizQuestion } from '@/api/generated/schema'

/**
 * An open question of a live quiz on the projector: its number, text and picture, the answers as tiles where the
 * type has them, the time left and how many have answered. Nothing of the solution shows while it is open.
 */
const props = defineProps<{
  state: LiveQuizHostState
  question: QuizQuestion
}>()

const { t } = useI18n()

const tiles = computed(() => liveTiles(
  props.question.quizQuestionType,
  props.question.config,
  props.state.order?.indices ?? [],
  [t('quiz.live.true'), t('quiz.live.false')],
).map(tile => ({ ...tile, correct: null })))
</script>

<template>
  <div class="flex flex-col gap-6" data-testid="live-question">
    <MutedText size="base" class="text-xl">{{ t('quiz.live.host.questionOf', { number: state.index + 1, count: state.count }) }}</MutedText>
    <PageHeader>{{ question.title }}</PageHeader>
    <p v-if="question.description" class="text-2xl whitespace-pre-line">{{ question.description }}</p>
    <AuthImage v-if="question.imageUrl" :src="questionImageUrl(question.id, 1024)" :alt="question.title"
               class="max-h-[40vh] w-auto self-center rounded-lg"/>
    <LiveQuizTiles v-if="tiles.length > 0" :tiles="tiles"/>
    <MutedText v-else size="base" class="text-xl">{{ t('quiz.live.host.answerOnPhone') }}</MutedText>
    <LiveQuizCountdown v-if="state.remainingMillis != null" :remaining-millis="state.remainingMillis" :total-seconds="state.secondsPerQuestion"/>
    <span class="text-2xl font-medium" data-testid="live-question-answered">
      {{ t('quiz.live.host.answered', { answered: state.answered, joined: state.participants.length }) }}
    </span>
  </div>
</template>
