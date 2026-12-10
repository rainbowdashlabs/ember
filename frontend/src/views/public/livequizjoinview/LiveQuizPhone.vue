/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import LiveQuizCountdown from '@/components/quiz/live/LiveQuizCountdown.vue'
import { TILE_TYPES } from '@/components/quiz/live/liveTiles'
import LiveQuizPhoneTiles from './LiveQuizPhoneTiles.vue'
import LiveQuizPhoneInput from './LiveQuizPhoneInput.vue'
import LiveQuizPhoneResult from './LiveQuizPhoneResult.vue'
import * as publicLiveQuiz from '@/api/publicLiveQuiz'
import { LiveQuizPhase, type LiveQuizPhoneState } from '@/api/generated/schema'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { useLiveQuizStream } from '@/composables/useLiveQuizStream'

/**
 * A live quiz on the phone of somebody who joined it, following the quiz through its stream: waiting for the
 * start, the open question to answer once, a note that the answer is in until the reveal, the own result after
 * each question and the final place at the end.
 */
const props = defineProps<{
  code: string
  token: string
  name: string
  initial: LiveQuizPhoneState
}>()

const HEADER_PICTURE_SIZE = 640

const { t } = useI18n()

const { state, ended, take, refresh } = useLiveQuizStream<LiveQuizPhoneState>({
  stream: () => publicLiveQuiz.liveQuizParticipantStream(props.code, props.token),
  poll: async () => (await publicLiveQuiz.getLiveQuizParticipant(props.code, props.token)).state,
})
take(props.initial)

const current = computed(() => state.value ?? props.initial)
const question = computed(() => current.value.question)
const tiled = computed(() => question.value !== null && TILE_TYPES.includes(question.value.quizQuestionType))
const imageSrc = computed(() => question.value?.imageUrl
  ? publicLiveQuiz.liveQuestionImageUrl(props.code, props.token, question.value.id, HEADER_PICTURE_SIZE)
  : null)

function pictureSrcOf(pictureKey: string): string {
  return publicLiveQuiz.livePictureUrl(props.code, props.token, pictureKey)
}

const { running: sending, failure, run: answer } = useAsyncAction(async (json: string) => {
  if (!question.value) return
  try {
    take(await publicLiveQuiz.answerLiveQuiz(props.code, props.token, question.value.id, json))
  } catch (e) {
    await refresh()
    if ((e as {response?: {status?: number}} | null)?.response?.status !== 409) throw e
  }
})
</script>

<template>
  <div class="space-y-4" data-testid="live-phone">
    <NeutralContainer v-if="ended" data-testid="live-phone-ended">
      <p class="text-center">{{ t('quiz.live.ended') }}</p>
    </NeutralContainer>
    <SuccessContainer v-if="!ended && current.phase === LiveQuizPhase.LOBBY">
      <div class="text-center space-y-2 py-4" data-testid="live-join-waiting">
        <AppIcon :icon="['fas', 'check-circle']" class="text-4xl text-success" />
        <SubHeader>{{ t('quiz.live.join.joinedAs', { name }) }}</SubHeader>
        <MutedText size="sm" tag="p">{{ t('quiz.live.join.waiting') }}</MutedText>
      </div>
    </SuccessContainer>
    <template v-else-if="!ended && current.phase === LiveQuizPhase.QUESTION && question">
      <MutedText size="sm" tag="p">{{ t('quiz.live.questionOf', { number: current.index + 1, count: current.count }) }}</MutedText>
      <LiveQuizCountdown v-if="current.remainingMillis != null" :remaining-millis="current.remainingMillis" :total-seconds="current.secondsPerQuestion" />
      <NeutralContainer v-if="current.answered" data-testid="live-phone-answered">
        <p class="text-center text-lg">{{ t('quiz.live.phone.answered') }}</p>
      </NeutralContainer>
      <template v-else-if="tiled">
        <SubHeader>{{ question.title }}</SubHeader>
        <p v-if="question.description" class="whitespace-pre-line" data-testid="live-phone-description">{{ question.description }}</p>
        <img v-if="imageSrc" :src="imageSrc" :alt="question.title" class="max-h-64 w-auto rounded-lg mx-auto">
        <LiveQuizPhoneTiles :key="question.id" :question="question" :indices="current.order?.indices ?? []" :busy="sending" @answer="answer" />
      </template>
      <LiveQuizPhoneInput v-else :key="question.id" :question="question" :order="current.order" :busy="sending"
                          :image-src="imageSrc" :picture-src-of="pictureSrcOf" @answer="answer" />
    </template>
    <LiveQuizPhoneResult v-else-if="current.result" :result="current.result" :final="current.phase === LiveQuizPhase.FINISHED" />
    <FailureAlert :failure="failure" />
  </div>
</template>
