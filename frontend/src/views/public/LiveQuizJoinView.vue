/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import SharedLinkShell from './SharedLinkShell.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Alert from '@/components/feedback/Alert.vue'
import Modal from '@/components/feedback/Modal.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import BaseButton from '@/components/button/BaseButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SearchInput from '@/components/input/text/SearchInput.vue'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import * as publicLiveQuiz from '@/api/publicLiveQuiz'
import type { LiveQuizJoinView as JoinView, LiveQuizParticipantView } from '@/api/generated/schema'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { heldLiveToken, storeLiveToken } from './liveQuizTokens'

/**
 * A live quiz joined on one's own phone, without a login: the station's members to pick from, a question whether
 * the name picked is really one's own, then the waiting screen. The phone keeps its participant token for the code,
 * so reloading the page rejoins instead of asking for the name again.
 */
const { t } = useI18n()
const route = useRoute()

const code = computed(() => String(route.params.code).trim().toUpperCase())

const join = ref<JoinView | null>(null)
const participant = ref<LiveQuizParticipantView | null>(null)
const picked = ref<{memberId: number; name: string} | null>(null)
const filter = ref('')

const shownNames = computed(() => {
  const needle = filter.value.trim().toLowerCase()
  const names = join.value?.names ?? []
  return needle ? names.filter(entry => entry.name.toLowerCase().includes(needle)) : names
})

const { running: loading, failure: loadFailure, run: loadNames } = useAsyncAction(async () => {
  join.value = await publicLiveQuiz.getLiveQuizJoin(code.value)
})

const { running: joining, failure: joinFailure, run: confirmJoin } = useAsyncAction(async () => {
  if (!picked.value) return
  try {
    const joined = await publicLiveQuiz.joinLiveQuiz(code.value, picked.value.memberId)
    storeLiveToken(code.value, joined.participantToken)
    picked.value = null
    await rejoin(joined.participantToken)
  } catch (e) {
    void loadNames()
    throw e
  }
})

const { running: rejoining, failure: rejoinFailure, run: rejoin } = useAsyncAction(async (token: string) => {
  try {
    participant.value = await publicLiveQuiz.getLiveQuizParticipant(code.value, token)
  } catch (e) {
    if (statusOf(e) !== 404) throw e
    storeLiveToken(code.value, null)
    await loadNames()
  }
})

function statusOf(e: unknown): number | null {
  return (e as {response?: {status?: number}} | null)?.response?.status ?? null
}

/**
 * Rejoins with the token this phone holds for the code, or shows the names where it holds none. A token the
 * server does not know any more is forgotten; any other failure keeps it, so a dropped connection does not cost
 * the phone its place.
 */
async function resume() {
  const token = heldLiveToken(code.value)
  if (token) await rejoin(token)
  else await loadNames()
}

onMounted(resume)
</script>

<template>
  <SharedLinkShell :brand="null">
    <div class="space-y-6 max-w-3xl mx-auto" data-testid="live-join-page">
      <SectionHeader v-if="participant || join">{{ participant?.title ?? join?.title }}</SectionHeader>

      <SuccessContainer v-if="participant">
        <div class="text-center space-y-2 py-4" data-testid="live-join-waiting">
          <font-awesome-icon :icon="['fas', 'check-circle']" class="text-4xl text-success" />
          <SubHeader>{{ t('quiz.live.join.joinedAs', { name: participant.name }) }}</SubHeader>
          <p class="text-sm text-(--text-muted)">{{ t('quiz.live.join.waiting') }}</p>
        </div>
      </SuccessContainer>

      <template v-else-if="rejoinFailure">
        <FailureAlert :failure="rejoinFailure"/>
        <PrimaryButton :disabled="rejoining" data-testid="live-join-retry" @click="resume">{{ t('quiz.live.join.retry') }}</PrimaryButton>
      </template>

      <template v-else>
        <Spinner v-if="loading || rejoining" size="lg"/>
        <FailureAlert :failure="loadFailure"/>
        <template v-if="join">
          <FieldHint>{{ t('quiz.live.join.pickHint') }}</FieldHint>
          <SearchInput v-model="filter" :placeholder="t('quiz.live.join.filter')" data-testid="live-join-filter"/>
          <Alert v-if="shownNames.length === 0" variant="info">{{ t('quiz.live.join.noNames') }}</Alert>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-2" data-testid="live-join-names">
            <BaseButton
              v-for="entry in shownNames"
              :key="entry.memberId"
              :disabled="entry.joined"
              class="!justify-start !py-3 border-2 border-bg-light-accent dark:border-bg-dark-accent rounded-lg text-left"
              data-testid="live-join-name"
              @click="picked = {memberId: entry.memberId, name: entry.name}"
            >
              <span class="font-medium">{{ entry.name }}</span>
              <span v-if="entry.joined" class="ml-2 text-xs text-(--text-muted)">{{ t('quiz.live.join.taken') }}</span>
            </BaseButton>
          </div>
        </template>
      </template>

      <Modal :model-value="picked !== null" @update:model-value="open => { if (!open) picked = null }">
        <div class="space-y-4" data-testid="live-join-confirm">
          <SubHeader>{{ t('quiz.live.join.confirmTitle', {name: picked?.name ?? ''}) }}</SubHeader>
          <p class="text-sm">{{ t('quiz.live.join.confirmText') }}</p>
          <FailureAlert :failure="joinFailure"/>
          <ButtonRow pair align="end">
            <SecondaryButton @click="picked = null">{{ t('quiz.live.join.notMe') }}</SecondaryButton>
            <PrimaryButton :disabled="joining" data-testid="live-join-confirm-yes" @click="confirmJoin">
              {{ t('quiz.live.join.itsMe') }}
            </PrimaryButton>
          </ButtonRow>
        </div>
      </Modal>
    </div>
  </SharedLinkShell>
</template>
