/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import TestRestrictions from './TestRestrictions.vue'
import TestLinkCard from './TestLinkCard.vue'
import TestAccessGrant from './TestAccessGrant.vue'
import TestAttemptList from './TestAttemptList.vue'
import PaperCodeEntry from './PaperCodeEntry.vue'
import PaperSheetList from './PaperSheetList.vue'
import TestEvaluation from './testevaluation/TestEvaluation.vue'
import PracticalSettingsCard from './PracticalSettingsCard.vue'
import TestDetailHeader from './TestDetailHeader.vue'
import TestInfoCard from './TestInfoCard.vue'
import TestSectionsList from './TestSectionsList.vue'
import FrozenQuestionsList from './FrozenQuestionsList.vue'
import PickQuestionModal from './PickQuestionModal.vue'
import type {
    AttemptResult, FrozenQuestionDetail, MemberGroup, PracticalSettings, QuizQuestion, QuizTestAttempt, QuizTestDetail,
    RestrictionMode, UserTag,
} from '@/api/generated/schema'
import type { MemberLike } from '@/components/input/select/memberOption'

const props = defineProps<{
  test: QuizTestDetail['test']
  detail: QuizTestDetail | null
  sections: QuizTestDetail['sections']
  attempts: QuizTestAttempt[]
  /** Called once an attempt was opened again or deleted, so the attempts are read anew. */
  onAttemptsChanged?: () => void | Promise<void>
  practicalResults: AttemptResult[]
  members: MemberLike[]
  frozenQuestions: FrozenQuestionDetail[]
  frozenLoading: boolean
  filteredAvailableQuestions: QuizQuestion[]
  allGroups: MemberGroup[]
  allTags: UserTag[]
  restrictionsDirty: boolean
  detailTabs: { key: string; label: string }[]
  timesDirty: boolean
  canConfigure: boolean
  canReadResults: boolean
  /** Whether letting a member in may waive the practical part: the test has one and the reader manages tests. */
  offersWithoutPractical: boolean
  catalogName: (catalogId: number) => string
  questionTypeName: (q: QuizQuestion) => string
  saveTimes: () => Promise<void>
}>()

const activeTab = defineModel<string>('activeTab', { required: true })
const editStartAt = defineModel<string>('editStartAt', { required: true })
const editEndAt = defineModel<string>('editEndAt', { required: true })
const showPickModal = defineModel<boolean>('showPickModal', { required: true })
const pickSearch = defineModel<string>('pickSearch', { required: true })
const selectedUserTypes = defineModel<string[]>('selectedUserTypes', { required: true })
const selectedGroupIds = defineModel<number[]>('selectedGroupIds', { required: true })
const selectedTagIds = defineModel<number[]>('selectedTagIds', { required: true })
const restrictionMode = defineModel<RestrictionMode>('restrictionMode', { required: true })

const emit = defineEmits<{
  activate: []
  close: []
  'mark-times-dirty': []
  generate: []
  'random-replace': [position: number]
  'pick-replace': [position: number]
  pick: [questionId: number]
  'save-restrictions': []
  grant: [memberId: number, closesAt: string | null, withoutPractical: boolean]
  'practical-loaded': [settings: PracticalSettings]
}>()

const { t } = useI18n()

/** Whether the test is active and its start has come, whether or not its end has passed. */
const hasStarted = computed(() => props.test.status === 'ACTIVE'
    && (!props.test.startAt || Date.now() >= Date.parse(props.test.startAt)))
/** Whether the test has started and its end has passed, when only make-up writers take it. */
const hasEnded = computed(() => hasStarted.value && !!props.test.endAt && Date.now() > Date.parse(props.test.endAt))
/** Whether the test runs now: active and inside its time window, which is when its link opens it to everybody. */
const isOpen = computed(() => hasStarted.value && !hasEnded.value)
const router = useRouter()

/** Counts the prints made on this page, so the sheet list reads the new sheets after each. */
const printCount = ref(0)

function onUserTypesUpdate(types: string[]) {
  selectedUserTypes.value = types
}

function onGroupIdsUpdate(ids: number[]) {
  selectedGroupIds.value = ids
}

function onTagIdsUpdate(ids: number[]) {
  selectedTagIds.value = ids
}

function onModeUpdate(mode: RestrictionMode) {
  restrictionMode.value = mode
}
</script>

<template>
  <TestDetailHeader
      :test="test"
      :detail="detail"
      :can-configure="canConfigure"
      :can-read-results="canReadResults"
      :members="members"
      @activate="emit('activate')"
      @close="emit('close')"
      @printed="printCount++"
  />

  <TabBar v-if="detailTabs.length > 1" v-model="activeTab" :tabs="detailTabs" linked />

  <template v-if="activeTab === 'test'">
    <TestInfoCard
        v-model:edit-start-at="editStartAt"
        v-model:edit-end-at="editEndAt"
        :test="test"
        :can-configure="canConfigure"
        :times-dirty="timesDirty"
        :save-times="saveTimes"
        @mark-dirty="emit('mark-times-dirty')"
    />

    <TestLinkCard v-if="canConfigure" :test-id="test.id" :open="isOpen" :ended="hasEnded" />

    <PracticalSettingsCard :test-id="test.id" @loaded="settings => emit('practical-loaded', settings)" />

    <TestSectionsList :sections="sections" :catalog-name="catalogName" />

    <FrozenQuestionsList
        v-if="canConfigure"
        :test="test"
        :frozen-questions="frozenQuestions"
        :frozen-loading="frozenLoading"
        :question-type-name="questionTypeName"
        @generate="emit('generate')"
        @random-replace="p => emit('random-replace', p)"
        @pick-replace="p => emit('pick-replace', p)"
    />

    <PickQuestionModal
        v-model="showPickModal"
        v-model:search="pickSearch"
        :questions="filteredAvailableQuestions"
        :question-type-name="questionTypeName"
        @pick="id => emit('pick', id)"
    />

    <TestRestrictions
        v-if="canReadResults"
        :all-groups="allGroups"
        :all-tags="allTags"
        :selected-user-types="selectedUserTypes"
        :selected-group-ids="selectedGroupIds"
        :selected-tag-ids="selectedTagIds"
        :restriction-mode="restrictionMode"
        :restrictions-dirty="canConfigure && restrictionsDirty"
        @update:selected-user-types="canConfigure && onUserTypesUpdate($event)"
        @update:selected-group-ids="canConfigure && onGroupIdsUpdate($event)"
        @update:selected-tag-ids="canConfigure && onTagIdsUpdate($event)"
        @update:restriction-mode="canConfigure && onModeUpdate($event)"
        @save="emit('save-restrictions')"
    />

    <TestAccessGrant v-if="canConfigure" :test-id="test.id" :members="members" :running="test.status === 'ACTIVE'"
                     :offers-without-practical="offersWithoutPractical"
                     @grant="(m, c, w) => emit('grant', m, c, w)" />
  </template>

  <template v-if="activeTab === 'results'">
    <PaperCodeEntry/>
    <PaperSheetList :test-id="test.id" :members="members" :reload-key="printCount"/>
    <TestAttemptList :test-id="test.id" :attempts="attempts" :members="members" :results="practicalResults"
                     :can-release="canConfigure" :on-attempts-changed="onAttemptsChanged" />
  </template>

  <TestEvaluation v-if="activeTab === 'evaluation'" :test-id="test.id" />

  <div class="flex justify-start">
    <SecondaryButton :icon="['fas', 'arrow-left']" @click="router.push({ name: 'quiz-tests' })">
      {{ t('quiz.tests.backToList') }}
    </SecondaryButton>
  </div>
</template>
