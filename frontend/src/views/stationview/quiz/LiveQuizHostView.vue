/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Alert from '@/components/feedback/Alert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LiveQuizLobby from './livequizhostview/LiveQuizLobby.vue'
import LiveQuizQuestionScreen from './livequizhostview/LiveQuizQuestionScreen.vue'
import LiveQuizRevealScreen from './livequizhostview/LiveQuizRevealScreen.vue'
import LiveQuizPodium from './livequizhostview/LiveQuizPodium.vue'
import LiveQuizControls from './livequizhostview/LiveQuizControls.vue'
import { endLiveQuiz, getLiveQuiz, goOnLiveQuiz, liveQuizStream, revealLiveQuiz } from '@/api/liveQuiz'
import { LiveQuizPhase, type LiveQuizHostState, type LiveQuizHostView } from '@/api/generated/schema'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { useLiveQuizStream } from '@/composables/useLiveQuizStream'

/**
 * A live quiz on the projector, full screen. It follows the quiz through its stream: the lobby with the code and
 * who joined, each question with its countdown, its reveal with the right answer and the top five, and the podium
 * at the end. The host's buttons sit below; once the quiz has ended, elsewhere or as idle, the page shows that.
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()

const sessionId = computed(() => String(route.params.id))
const session = ref<LiveQuizHostView | null>(null)
const missing = ref(false)

const { state, ended, refused, take } = useLiveQuizStream<LiveQuizHostState>({
  stream: () => liveQuizStream(sessionId.value),
  poll: async () => (await getLiveQuiz(sessionId.value)).state,
})

const { running: loading, failure, run: load } = useAsyncAction(async () => {
  try {
    session.value = await getLiveQuiz(sessionId.value)
    take(session.value.state)
  } catch (e) {
    if ((e as {response?: {status?: number}} | null)?.response?.status !== 404) throw e
    missing.value = true
  }
})

const { running: acting, failure: actFailure, run: act } = useAsyncAction(async (action: 'goOn' | 'reveal' | 'end') => {
  if (action === 'end') {
    await endLiveQuiz(sessionId.value)
    await router.push({ name: 'quiz-catalogs' })
    return
  }
  take(action === 'goOn' ? await goOnLiveQuiz(sessionId.value) : await revealLiveQuiz(sessionId.value))
})

const gone = computed(() => ended.value || missing.value)
const phase = computed(() => state.value?.phase ?? LiveQuizPhase.LOBBY)
const question = computed(() => state.value?.question ?? null)

onMounted(() => void load())
</script>

<template>
  <main class="min-h-screen bg-bg-light dark:bg-bg-dark text-(--text) p-6 sm:p-10 flex flex-col gap-6" data-testid="live-host-page">
    <Alert v-if="gone" variant="info" data-testid="live-host-gone">
      <p>{{ t('quiz.live.host.gone') }}</p>
      <SecondaryButton @click="router.push({ name: 'quiz-catalogs' })">{{ t('quiz.live.host.toCatalogs') }}</SecondaryButton>
    </Alert>
    <Alert v-else-if="refused" variant="error" data-testid="live-host-refused">{{ t('quiz.live.host.refused') }}</Alert>
    <template v-else>
      <Spinner v-if="loading && !session" size="lg" />
      <FailureAlert :failure="failure ?? actFailure" />
      <template v-if="session && state">
        <LiveQuizLobby v-if="phase === LiveQuizPhase.LOBBY" :session="session" :participants="state.participants" />
        <LiveQuizQuestionScreen v-else-if="phase === LiveQuizPhase.QUESTION && question" :state="state" :question="question" />
        <LiveQuizRevealScreen v-else-if="phase === LiveQuizPhase.REVEAL && question" :state="state" :question="question" />
        <LiveQuizPodium v-else-if="phase === LiveQuizPhase.FINISHED" :title="session.title" :ranking="state.ranking" />
        <LiveQuizControls :phase="phase" :last="state.index + 1 >= state.count" :busy="acting" @go-on="act('goOn')" @reveal="act('reveal')" @end="act('end')" />
      </template>
    </template>
  </main>
</template>
