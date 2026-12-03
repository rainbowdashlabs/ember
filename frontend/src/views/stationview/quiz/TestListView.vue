/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import { StationPermission, type QuizAvailableTest, type QuizTest, type QuizTestSummary } from '@/api/generated/schema'
import { quiz } from '@/api'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { useBreakpoint } from '@/composables/useBreakpoint'
import TabBar from '@/components/navigation/TabBar.vue'
import TestList from './testlistview/TestList.vue'
import ResultsList from './testlistview/ResultsList.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import { useConfirmAction } from '@/composables/useConfirmAction'
import { usePracticalNotes } from './testlistview/usePracticalNotes'

const { t } = useI18n()
const router = useRouter()
const { hasPermission, loaded } = useSession()
const canConfigure = () => hasPermission(StationPermission.TEST_CONFIGURE)
const canReadResults = () => hasPermission(StationPermission.TEST_RESULT_READ)
const { isMobile } = useBreakpoint()

const activeTab = ref('tests')
const tabs = computed(() => {
  const t_ = [{ key: 'tests', label: t('quiz.tests.tabTests') }]
  if (canReadResults()) t_.push({ key: 'results', label: t('quiz.tests.tabResults') })
  return t_
})

const testSummaries = ref<QuizTestSummary[]>([])
const tests = ref<QuizTest[]>([])
const availableTests = ref<QuizAvailableTest[]>([])
const practicalNotes = usePracticalNotes()

interface PendingConfirm {
  message: string
  action: () => Promise<void>
}

function attemptCount(test: QuizTest): number {
  const summary = testSummaries.value.find(s => s.test.id === test.id)
  return summary?.attemptCount ?? 0
}

function attemptStatus(test: QuizTest): string | null {
  const available = availableTests.value.find(a => a.test.id === test.id)
  return available?.attemptStatus ?? null
}

function isSubmitted(test: QuizTest): boolean {
  const status = attemptStatus(test)
  return status === 'SUBMITTED' || status === 'GRADED'
}

const { loading, failure, reload: loadData } = useAsyncLoader(async () => {
  if (canReadResults()) {
    testSummaries.value = await quiz.listTests()
    tests.value = testSummaries.value.map(s => s.test)
    availableTests.value = []
  } else {
    testSummaries.value = []
    availableTests.value = await quiz.listAvailableTests()
    tests.value = availableTests.value.map(a => a.test)
    void practicalNotes.load(tests.value.filter(isSubmitted).map(test => test.id))
  }
}, { autoLoad: false })

/**
 * Deleting a test, asked about first and followed by reading the list back.
 *
 * <p>The two halves belong to the lifecycle, so a test that is gone and a list that then failed to
 * refresh does not read as a test that would not go. The refusal itself used to be caught and
 * dropped: a delete the server turned down showed nothing whatever.
 */
const confirmAction = useConfirmAction<PendingConfirm>({
  onConfirm: pending => pending.action(),
  onSuccess: () => loadData(),
  failure,
})

function showConfirm(message: string, action: () => Promise<void>) {
  confirmAction.request({message, action})
}

function deleteTest(test: QuizTest) {
  showConfirm(t('quiz.tests.confirmDelete'), () => quiz.deleteTest(test.id))
}

/** Whether the reader's own attempt at a test was entered from a paper sheet. */
function onPaper(test: QuizTest): boolean {
  return availableTests.value.find(a => a.test.id === test.id)?.onPaper ?? false
}

function attemptStartedAt(test: QuizTest): string | null {
  const available = availableTests.value.find(a => a.test.id === test.id)
  return available?.startedAt ?? null
}

function attemptSubmittedAt(test: QuizTest): string | null {
  const available = availableTests.value.find(a => a.test.id === test.id)
  return available?.submittedAt ?? null
}

watch(loaded, (v) => { if (v) loadData() }, { immediate: true })
</script>

<template>
  <ViewContent :title="t('pages.quiz-tests.title')" :subtitle="t('pages.quiz-tests.subtitle')">
    <div class="space-y-6">
      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>

      <template v-if="!loading">
        <div class="flex items-center justify-end">
          <PrimaryButton v-if="canConfigure()" :icon="['fas', 'plus']" @click="router.push({ name: 'quiz-test-create' })">
            {{ t('quiz.tests.create') }}
          </PrimaryButton>
        </div>

        <TabBar v-if="tabs.length > 1" v-model="activeTab" :tabs="tabs" linked />

        <EmptyState v-if="tests.length === 0">{{ t('quiz.tests.noTests') }}</EmptyState>

        <TestList
          v-if="activeTab === 'tests'"
          :tests="tests"
          :is-mobile="isMobile"
          :can-configure="canConfigure()"
          :can-read-results="canReadResults()"
          :submitted-for="isSubmitted"
          :on-paper-for="onPaper"
          :practical-for="test => practicalNotes.stateOf(test.id)"
          :attempt-count-for="attemptCount"
          :attempt-started-at-for="attemptStartedAt"
          :attempt-submitted-at-for="attemptSubmittedAt"
          @take="(test) => router.push({ name: 'quiz-test-take', params: { id: test.id } })"
          @edit="(test) => router.push({ name: 'quiz-test-edit', params: { id: test.id } })"
          @remove="deleteTest"
        />

        <ResultsList
          v-if="activeTab === 'results'"
          :summaries="testSummaries"
        />
      </template>

      <ConfirmDeleteModal
        v-model="confirmAction.show.value"
        :message="confirmAction.target.value?.message ?? ''"
        @confirm="confirmAction.confirm"
      />
    </div>
  </ViewContent>
</template>
