/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Alert from '@/components/feedback/Alert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import LiveQuizLobby from './livequizhostview/LiveQuizLobby.vue'
import { endLiveQuiz, getLiveQuiz } from '@/api/liveQuiz'
import type { LiveQuizHostView } from '@/api/generated/schema'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { useAsyncLoader } from '@/composables/useAsyncLoader'

/**
 * A live quiz on the projector, full screen: the code and QR code phones join with and who joined so far. The
 * page asks for who joined every few seconds while it is open, and stops once the quiz is gone, ended elsewhere or
 * dropped as idle. Ending the quiz asks once, because phones that hold its code are turned away from then on.
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()

const POLL_MS = 3000

const sessionId = computed(() => String(route.params.id))
const session = ref<LiveQuizHostView | null>(null)
const askingEnd = ref(false)
let poll: ReturnType<typeof setInterval> | null = null

const gone = ref(false)

function stopPolling() {
  if (poll) clearInterval(poll)
  poll = null
}

const { loading, failure, reload } = useAsyncLoader(async () => {
  try {
    session.value = await getLiveQuiz(sessionId.value)
  } catch (e) {
    if ((e as {response?: {status?: number}} | null)?.response?.status !== 404) throw e
    gone.value = true
    session.value = null
    stopPolling()
  }
}, { autoLoad: false })

const { running: ending, failure: endFailure, run: end } = useAsyncAction(async () => {
  await endLiveQuiz(sessionId.value)
  await router.push({ name: 'quiz-catalogs' })
})

onMounted(() => {
  void reload()
  poll = setInterval(() => { void reload() }, POLL_MS)
})

onBeforeUnmount(stopPolling)
</script>

<template>
  <main class="min-h-screen bg-bg-light dark:bg-bg-dark text-(--text) p-6 sm:p-10 flex flex-col gap-6" data-testid="live-host-page">
    <Spinner v-if="loading && !session && !gone" size="lg" />
    <Alert v-if="gone" variant="info" data-testid="live-host-gone">
      <p>{{ t('quiz.live.host.gone') }}</p>
      <SecondaryButton @click="router.push({ name: 'quiz-catalogs' })">{{ t('quiz.live.host.toCatalogs') }}</SecondaryButton>
    </Alert>
    <FailureAlert :failure="failure" />
    <template v-if="session">
      <LiveQuizLobby :session="session" />
      <Alert v-if="askingEnd" variant="info" data-testid="live-host-end-confirm">
        <p>{{ t('quiz.live.host.endConfirm') }}</p>
        <FailureAlert :failure="endFailure" />
        <ButtonRow pair align="end">
          <SecondaryButton @click="askingEnd = false">{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton :disabled="ending" data-testid="live-host-end-yes" @click="end">{{ t('quiz.live.host.end') }}</PrimaryButton>
        </ButtonRow>
      </Alert>
      <ButtonRow v-else align="end">
        <ErrorButton :icon="['fas', 'circle-xmark']" data-testid="live-host-end" @click="askingEnd = true">{{ t('quiz.live.host.end') }}</ErrorButton>
      </ButtonRow>
    </template>
  </main>
</template>
