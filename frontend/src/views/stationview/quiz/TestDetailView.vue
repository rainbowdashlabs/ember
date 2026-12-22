/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {RestrictionMode, StationPermission} from '@/api/generated/schema'
import type {
    AttemptResult, FrozenQuestionDetail, MemberGroup, MemberWithName, QuizCatalog, QuizQuestion, QuizTestAttempt, QuizTestDetail,
    UserTag,
} from '@/api/generated/schema'
import { quiz, stationMembers, memberGroups, userTags } from '@/api'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import TestDetailBody from './testdetailview/TestDetailBody.vue'
import { useConfirmAction } from '@/composables/useConfirmAction'
import { instantToLocalInput } from '@/util/format'
import { describeFailure } from '@/util/failure'
import { userTypesOf } from '@/util/stationUserTypes'

const { t } = useI18n()
const route = useRoute()
const { hasPermission, loaded } = useSession()
const canConfigure = () => hasPermission(StationPermission.TEST_CONFIGURE)
const canReadResults = () => hasPermission(StationPermission.TEST_RESULT_READ)
const canManageTests = () => hasPermission(StationPermission.TEST_MANAGER)
/** Whether the test has a practical part, as its practical settings were last read on this page. */
const hasPractical = ref(false)

const activeTab = ref('test')
const detailTabs = computed(() => {
  const t_ = [{ key: 'test', label: t('quiz.tests.tabTest') }]
  if (canReadResults()) t_.push({ key: 'results', label: t('quiz.tests.tabResults') })
  if (canReadResults()) t_.push({ key: 'evaluation', label: t('quiz.tests.tabEvaluation') })
  return t_
})


const testId = computed(() => Number(route.params.id))

const detail = ref<QuizTestDetail | null>(null)
const attempts = ref<QuizTestAttempt[]>([])
const practicalResults = ref<AttemptResult[]>([])
const catalogs = ref<QuizCatalog[]>([])
const members = ref<MemberWithName[]>([])

const frozenQuestions = ref<FrozenQuestionDetail[]>([])
const frozenLoading = ref(false)
const showPickModal = ref(false)
const pickPosition = ref<number | null>(null)
const availableQuestions = ref<QuizQuestion[]>([])
const pickSearch = ref('')

const allGroups = ref<MemberGroup[]>([])
const allTags = ref<UserTag[]>([])
const selectedUserTypes = ref<string[]>([])
const selectedGroupIds = ref<number[]>([])
const selectedTagIds = ref<number[]>([])
const restrictionMode = ref<RestrictionMode>(RestrictionMode.AND)
/** The members the test is put to by name, which this screen does not edit and sends back as read. */
const keptMemberIds = ref<number[]>([])
const restrictionsDirty = ref(false)

interface PendingConfirm {
  message: string
  /** Whatever the act answers with is ignored; the page is caught up separately afterwards. */
  action: () => Promise<unknown>
}

const test = computed(() => detail.value?.test ?? null)
const sections = computed(() => detail.value?.sections ?? [])

/**
 * The test's own title at the head of the page, because "Test" is the word above every one of them
 * and it is what the tab, the history and a bookmark carry. It holds the place while the test loads
 * and where it cannot be loaded at all.
 */
const pageTitle = computed(() => test.value?.title || t('pages.quiz-test-detail.title'))

function catalogName(catalogId: number): string {
  return catalogs.value.find(c => c.id === catalogId)?.name ?? `#${catalogId}`
}

const editStartAt = ref('')
const editEndAt = ref('')
const timesDirty = ref(false)

function markTimesDirty() { timesDirty.value = true }

/**
 * Writes the opening and closing times, then reads the test back.
 *
 * <p>The two are answered for separately: times the server had already taken, followed by a page
 * that would not refresh, used to show that the times had been refused.
 */
async function saveTimes() {
  if (!test.value) return
  failure.value = null
  try {
    await quiz.updateTest(test.value.id, {
      title: test.value.title, description: test.value.description,
      timeLimit: test.value.timeLimit, shuffle: test.value.shuffle,
      startAt: editStartAt.value ? new Date(editStartAt.value).toISOString() : null,
      endAt: editEndAt.value ? new Date(editEndAt.value).toISOString() : null,
    })
    timesDirty.value = false
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
  await reload()
}

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [d, catalogList] = await Promise.all([quiz.getTest(testId.value), quiz.listCatalogs()])
  detail.value = d
  catalogs.value = catalogList.catalogs
  editStartAt.value = instantToLocalInput(d.test.startAt)
  editEndAt.value = instantToLocalInput(d.test.endAt)
  timesDirty.value = false

  if (canReadResults()) {
    loadFrozenQuestions()
    const [attemptList, results, memberList, groupList, tagList, restrictions] = await Promise.all([
      quiz.listAttempts(testId.value),
      quiz.listPracticalResults(testId.value),
      stationMembers.listMembers(),
      memberGroups.listGroups(),
      userTags.listChoosableTags(),
      quiz.getRestrictions(testId.value),
    ])
    attempts.value = attemptList
    practicalResults.value = results
    members.value = memberList
    allGroups.value = groupList
    allTags.value = tagList
    selectedUserTypes.value = restrictions.userTypes ?? []
    selectedGroupIds.value = restrictions.groupIds ?? []
    selectedTagIds.value = restrictions.tagIds ?? []
    restrictionMode.value = restrictions.mode ?? RestrictionMode.AND
    keptMemberIds.value = restrictions.memberIds
    restrictionsDirty.value = false
  }
}, {autoLoad: loaded.value})

/** Reads the attempts and their results anew, after one was opened again or deleted. */
async function reloadAttempts() {
  const [attemptList, results] = await Promise.all([
    quiz.listAttempts(testId.value),
    quiz.listPracticalResults(testId.value),
  ])
  attempts.value = attemptList
  practicalResults.value = results
}

/**
 * Opening and closing a test, both asked about first and both followed by reading the test back.
 *
 * <p>The two halves are the lifecycle's to keep apart, so a test that was opened and a page that
 * then failed to refresh does not read as a test that would not open. What this used to do was
 * worse than either: the refusal was caught and dropped, and a test that stayed shut showed nothing.
 */
const confirmAction = useConfirmAction<PendingConfirm>({
  onConfirm: async pending => { await pending.action() },
  onSuccess: () => reload(),
  failure,
})

function showConfirm(message: string, action: () => Promise<unknown>) {
  confirmAction.request({message, action})
}

/** An empty question sheet and one that could not be read are different answers, so they read so. */
async function loadFrozenQuestions() {
  try { frozenQuestions.value = await quiz.listFrozenQuestions(testId.value) }
  catch (e) {
    frozenQuestions.value = []
    failure.value = describeFailure(e, t)
  }
}

async function generateQuestions() {
  frozenLoading.value = true
  failure.value = null
  try { frozenQuestions.value = await quiz.generateFrozenQuestions(testId.value) }
  catch (e) { failure.value = describeFailure(e, t) }
  finally { frozenLoading.value = false }
}

function questionTypeName(q: QuizQuestion): string {
  return t(`quiz.questionTypes.${q.quizQuestionType}`)
}

async function randomReplace(position: number) {
  failure.value = null
  try { frozenQuestions.value = await quiz.randomReplaceFrozenQuestion(testId.value, position) }
  catch (e) { failure.value = describeFailure(e, t) }
}

async function openPickModal(position: number) {
  pickPosition.value = position
  pickSearch.value = ''
  failure.value = null
  try {
    availableQuestions.value = await quiz.listAvailableReplacements(testId.value)
    showPickModal.value = true
  } catch (e) { failure.value = describeFailure(e, t) }
}

async function pickQuestion(questionId: number) {
  if (pickPosition.value === null) return
  failure.value = null
  try {
    frozenQuestions.value = await quiz.replaceFrozenQuestion(testId.value, pickPosition.value, questionId)
    showPickModal.value = false
    pickPosition.value = null
  } catch (e) { failure.value = describeFailure(e, t) }
}

const filteredAvailableQuestions = computed(() => {
  const search = pickSearch.value.toLowerCase().trim()
  if (!search) return availableQuestions.value
  return availableQuestions.value.filter(q =>
    q.title.toLowerCase().includes(search) || questionTypeName(q).toLowerCase().includes(search),
  )
})

function activateTest() {
  showConfirm(t('quiz.tests.confirmActivate'), () => quiz.activateTest(testId.value))
}

function closeTest() {
  showConfirm(t('quiz.tests.confirmClose'), () => quiz.closeTest(testId.value))
}

function onUserTypesUpdate(types: string[]) {
  selectedUserTypes.value = types
  restrictionsDirty.value = true
}

function onGroupIdsUpdate(ids: number[]) {
  selectedGroupIds.value = ids
  restrictionsDirty.value = true
}

function onTagIdsUpdate(ids: number[]) {
  selectedTagIds.value = ids
  restrictionsDirty.value = true
}

function onModeUpdate(mode: RestrictionMode) {
  restrictionMode.value = mode
  restrictionsDirty.value = true
}

async function saveRestrictions() {
  failure.value = null
  try {
    await quiz.setRestrictions(testId.value, {
      userTypes: userTypesOf(selectedUserTypes.value),
      groupIds: selectedGroupIds.value,
      tagIds: selectedTagIds.value,
      memberIds: keptMemberIds.value,
      mode: restrictionMode.value,
    })
    restrictionsDirty.value = false
  } catch (e) { failure.value = describeFailure(e, t) }
}

async function grantAccess(memberId: number, closesAt: string | null, withoutPractical: boolean) {
  failure.value = null
  try { await quiz.grantAccess(testId.value, memberId, closesAt, withoutPractical) }
  catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  if (!withoutPractical) return
  try { await reloadAttempts() }
  catch (e) { failure.value = describeFailure(e, t) }
}

watch(loaded, (isLoaded) => { if (isLoaded) reload() })
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-test-detail.subtitle')">
    <div class="space-y-6">
      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>

      <TestDetailBody
          v-if="!loading && test"
          v-model:active-tab="activeTab" v-model:edit-start-at="editStartAt" v-model:edit-end-at="editEndAt"
          v-model:show-pick-modal="showPickModal" v-model:pick-search="pickSearch"
          :test="test" :detail="detail" :sections="sections"
          :attempts="attempts" :on-attempts-changed="reloadAttempts" :practical-results="practicalResults" :members="members" :frozen-questions="frozenQuestions"
          :frozen-loading="frozenLoading" :filtered-available-questions="filteredAvailableQuestions"
          :all-groups="allGroups" :all-tags="allTags" :restrictions-dirty="restrictionsDirty"
          :detail-tabs="detailTabs" :times-dirty="timesDirty"
          :can-configure="canConfigure()" :can-read-results="canReadResults()" :offers-without-practical="canManageTests() && hasPractical"
          :catalog-name="catalogName" :question-type-name="questionTypeName"
          :save-times="saveTimes" :selected-user-types="selectedUserTypes"
          :selected-group-ids="selectedGroupIds" :selected-tag-ids="selectedTagIds" :restriction-mode="restrictionMode"
          @update:restriction-mode="onModeUpdate"
          @update:selected-user-types="onUserTypesUpdate"
          @update:selected-group-ids="onGroupIdsUpdate" @update:selected-tag-ids="onTagIdsUpdate"
          @activate="activateTest" @close="closeTest" @mark-times-dirty="markTimesDirty"
          @generate="generateQuestions" @random-replace="randomReplace" @pick-replace="openPickModal"
          @pick="pickQuestion" @save-restrictions="saveRestrictions" @grant="grantAccess" @practical-loaded="settings => hasPractical = settings.runId !== null"
      />

      <Modal v-model="confirmAction.show.value">
        <div class="space-y-4">
          <p class="text-sm">{{ confirmAction.target.value?.message ?? '' }}</p>
          <ButtonRow pair align="end">
            <SecondaryButton @click="confirmAction.show.value = false">{{ t('common.cancel') }}</SecondaryButton>
            <PrimaryButton @click="confirmAction.confirm">{{ t('common.confirm') }}</PrimaryButton>
          </ButtonRow>
        </div>
      </Modal>
    </div>
  </ViewContent>
</template>
