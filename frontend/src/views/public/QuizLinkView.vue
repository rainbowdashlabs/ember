/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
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
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import TestTakeRunner from '@/views/stationview/quiz/testtakeview/TestTakeRunner.vue'
import PracticalNoteCallout from '@/views/stationview/quiz/testtakeview/PracticalNoteCallout.vue'
import {linkSource} from '@/views/stationview/quiz/testtakeview/takeSource'
import * as publicQuizLink from '@/api/publicQuizLink'
import type {QuizLinkView as LinkView} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {getItem, setItem} from '@/api/storage'

/**
 * A test taken by link on one's own phone, without a login: the names the test is meant for, a question whether
 * the name picked is really one's own, then the test. The phone keeps the token of its attempt for this link, so
 * reloading the page goes on with the test instead of asking for the name again. A name already writing on another
 * device can be picked too: after a second question the attempt moves here with its answers, so a test goes on
 * when the first device runs empty.
 */
const {t} = useI18n()
const route = useRoute()

const linkToken = computed(() => String(route.params.token))

const link = ref<LinkView | null>(null)
const attemptToken = ref<string | null>(null)
const picked = ref<{memberId: number; name: string; taken: boolean} | null>(null)
const title = ref('')

const ATTEMPTS_KEY = 'quizLink.attempts'

/** The attempt tokens this device holds, by the link they were picked on. */
function heldTokens(): Record<string, string> {
  try {
    const raw = getItem(ATTEMPTS_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : {}
    return parsed && typeof parsed === 'object' ? parsed as Record<string, string> : {}
  } catch {
    return {}
  }
}

function stored(): string | null {
  return heldTokens()[linkToken.value] ?? null
}

function store(token: string | null) {
  const held = heldTokens()
  if (token) held[linkToken.value] = token
  else delete held[linkToken.value]
  setItem(ATTEMPTS_KEY, JSON.stringify(held))
}

const {running: loading, failure: loadFailure, run: loadNames} = useAsyncAction(async () => {
  link.value = await publicQuizLink.getQuizLink(linkToken.value)
  title.value = link.value.title
})

const {running: claiming, failure: claimFailure, run: claim} = useAsyncAction(async () => {
  if (!picked.value) return
  try {
    const claimed = await publicQuizLink.claimQuizLink(linkToken.value, picked.value.memberId, picked.value.taken)
    store(claimed.attemptToken)
    attemptToken.value = claimed.attemptToken
    picked.value = null
  } catch (e) {
    void loadNames()
    throw e
  }
})

const {running: resuming, failure: resumeFailure, run: resumeHeld} = useAsyncAction(async (token: string) => {
  try {
    await publicQuizLink.getLinkAttempt(token)
  } catch (e) {
    if (statusOf(e) !== 404) throw e
    store(null)
    await loadNames()
    return
  }
  attemptToken.value = token
})

function statusOf(e: unknown): number | null {
  return (e as {response?: {status?: number}} | null)?.response?.status ?? null
}

/** Lets this device pick another name, after its sheet was handed in. */
async function pickAnother() {
  store(null)
  attemptToken.value = null
  await loadNames()
}

/**
 * Goes on with the attempt this phone holds for the link, or shows the names where it holds none. A token the
 * server does not know any more is forgotten; any other failure, a dropped connection for example, keeps it, so
 * the phone does not lose its attempt to a passing error.
 */
async function resume() {
  const token = stored()
  if (token) await resumeHeld(token)
  else await loadNames()
}

onMounted(resume)
</script>

<template>
  <SharedLinkShell :brand="null">
    <div class="space-y-6 max-w-3xl mx-auto" data-testid="quiz-link-page">
      <SectionHeader v-if="title">{{ title }}</SectionHeader>

      <template v-if="attemptToken">
        <Alert variant="info" data-testid="quiz-link-background-hint">{{ t('quiz.linkTake.stayHint') }}</Alert>
        <TestTakeRunner :key="attemptToken" :source="linkSource(attemptToken)" @loaded="sheet => title = sheet.title">
          <template #finished="{ sheet }">
            <SuccessContainer>
              <div class="text-center space-y-2 py-4" data-testid="quiz-link-done">
                <font-awesome-icon :icon="['fas', 'check-circle']" class="text-4xl text-success" />
                <SubHeader>{{ t('quiz.attempt.submitted') }}</SubHeader>
                <p class="text-sm text-(--text-muted)">{{ t('quiz.linkTake.doneInfo') }}</p>
              </div>
            </SuccessContainer>
            <PracticalNoteCallout :given="sheet?.practicalNote ?? null"/>
            <SecondaryButton data-testid="quiz-link-pick-another" @click="pickAnother">{{ t('quiz.linkTake.pickAnother') }}</SecondaryButton>
          </template>
        </TestTakeRunner>
      </template>

      <template v-else-if="resumeFailure">
        <FailureAlert :failure="resumeFailure"/>
        <PrimaryButton :disabled="resuming" data-testid="quiz-link-retry" @click="resume">{{ t('quiz.linkTake.retry') }}</PrimaryButton>
      </template>

      <template v-else>
        <Spinner v-if="loading || resuming" size="lg"/>
        <FailureAlert :failure="loadFailure"/>
        <template v-if="link">
          <p v-if="link.description" class="text-sm">{{ link.description }}</p>
          <FieldHint>{{ t('quiz.linkTake.pickHint') }}</FieldHint>
          <Alert v-if="link.names.length === 0" variant="info">{{ t('quiz.linkTake.noNames') }}</Alert>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-2" data-testid="quiz-link-names">
            <BaseButton
              v-for="entry in link.names"
              :key="entry.memberId"
              class="!justify-start !py-3 border-2 border-bg-light-accent dark:border-bg-dark-accent rounded-lg text-left"
              data-testid="quiz-link-name"
              @click="picked = {memberId: entry.memberId, name: entry.name, taken: entry.taken}"
            >
              <span class="font-medium">{{ entry.name }}</span>
              <span v-if="entry.taken" class="ml-2 text-xs text-(--text-muted)">{{ t('quiz.linkTake.taken') }}</span>
            </BaseButton>
          </div>
        </template>
      </template>

      <Modal :model-value="picked !== null" @update:model-value="open => { if (!open) picked = null }">
        <div class="space-y-4" data-testid="quiz-link-confirm">
          <SubHeader>{{ t('quiz.linkTake.confirmTitle', {name: picked?.name ?? ''}) }}</SubHeader>
          <p class="text-sm">{{ t('quiz.linkTake.confirmText') }}</p>
          <Alert v-if="picked?.taken" variant="info" data-testid="quiz-link-take-over">{{ t('quiz.linkTake.takeOverText') }}</Alert>
          <FailureAlert :failure="claimFailure"/>
          <ButtonRow pair align="end">
            <SecondaryButton @click="picked = null">{{ t('quiz.linkTake.notMe') }}</SecondaryButton>
            <PrimaryButton :disabled="claiming" data-testid="quiz-link-confirm-yes" @click="claim">
              {{ picked?.taken ? t('quiz.linkTake.takeOver') : t('quiz.linkTake.itsMe') }}
            </PrimaryButton>
          </ButtonRow>
        </div>
      </Modal>
    </div>
  </SharedLinkShell>
</template>
