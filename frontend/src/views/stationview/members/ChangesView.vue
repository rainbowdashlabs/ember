/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import type {ChangeEntry} from '@/api/profileFieldChanges'
import {StationPermission, type EnrichedMemberChangeSummary} from '@/api/generated/schema'
import {profileFieldChanges} from '@/api'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useChangeAcknowledgement} from '@/composables/useChangeAcknowledgement'
import PendingTabContent from './changesview/PendingTabContent.vue'
import NameRequestsPanel from './changesview/NameRequestsPanel.vue'
import FieldSuggestionsPanel from './changesview/FieldSuggestionsPanel.vue'
import HistoryTabContent from './changesview/HistoryTabContent.vue'
import {formatDateTime} from '@/util/format'
import {describeFailure} from '@/util/failure'

const {t} = useI18n()
const router = useRouter()
const route = useRoute()
const {sessionInfo, hasPermission} = useSession()

/**
 * Whether the reader reviews changes to profiles, which the change list and its history need. Somebody who
 * only decides suggested answers, as a group looking after a field does, sees those and nothing else.
 */
const reviewsChanges = computed(() =>
  hasPermission(StationPermission.MEMBER_CHANGES) || hasPermission(StationPermission.MEMBER_GUARDIAN))

const waitingSuggestions = ref<number | null>(null)

const activeTab = ref('pending')
const tabs = computed(() => reviewsChanges.value
  ? [
      {key: 'pending', label: t('memberChanges.tabPending')},
      {key: 'history', label: t('memberChanges.tabHistory')},
    ]
  : [])

const summaries = ref<EnrichedMemberChangeSummary[]>([])
const expandedMemberId = ref<number | null>(null)
const memberChanges = ref<ChangeEntry[]>([])
const loadingChanges = ref(false)

const historyChanges = ref<ChangeEntry[]>([])
const historyTotal = ref(0)
const historyOffset = ref(0)
const historyLimit = 20
const loadingHistory = ref(false)

const currentMemberId = () => sessionInfo.value?.member?.id ?? 0

const {loading, failure} = useAsyncLoader(async () => {
  if (!reviewsChanges.value) return
  summaries.value = await profileFieldChanges.getPendingSummary()
})

async function toggleMember(memberId: number) {
  if (expandedMemberId.value === memberId) {
    expandedMemberId.value = null
    memberChanges.value = []
    return
  }
  expandedMemberId.value = memberId
  loadingChanges.value = true
  try {
    const allChanges = await profileFieldChanges.getChanges(memberId)
    memberChanges.value = allChanges.filter(c => c.requiresAcknowledgement)
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    loadingChanges.value = false
  }
}

const {
  acknowledgeComment,
  showCommentForChangeId,
  acknowledging,
  failure: acknowledgeFailure,
  isAcknowledgedByMe,
  acknowledgeChange,
  acknowledgeAll: acknowledgeAllForMember,
  toggleComment,
} = useChangeAcknowledgement(currentMemberId, () => reloadExpanded())

async function reloadExpanded() {
  summaries.value = await profileFieldChanges.getPendingSummary()
  if (expandedMemberId.value != null) {
    const stillInList = summaries.value.some(s => s.memberId === expandedMemberId.value)
    if (stillInList) {
      const allChanges = await profileFieldChanges.getChanges(expandedMemberId.value)
      memberChanges.value = allChanges.filter(c => c.requiresAcknowledgement)
    } else {
      expandedMemberId.value = null
      memberChanges.value = []
    }
  }
}

function goToDetail(memberId: number) {
  router.push({name: 'members-detail', params: {id: memberId}})
}

async function loadHistory() {
  loadingHistory.value = true
  failure.value = null
  try {
    const res = await profileFieldChanges.getAllChanges(historyOffset.value, historyLimit)
    historyChanges.value = res.changes
    historyTotal.value = res.total
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    loadingHistory.value = false
  }
}

function historyPrevPage() {
  historyOffset.value = Math.max(0, historyOffset.value - historyLimit)
  loadHistory()
}

function historyNextPage() {
  if (historyOffset.value + historyLimit < historyTotal.value) {
    historyOffset.value += historyLimit
    loadHistory()
  }
}

const historyPage = () => Math.floor(historyOffset.value / historyLimit) + 1
const historyTotalPages = () => Math.ceil(historyTotal.value / historyLimit)

function onTabChange(tab: string) {
  activeTab.value = tab
  if (tab === 'history' && historyChanges.value.length === 0) {
    loadHistory()
  }
}

/** A notice names the tab in the address, since it cannot carry the part the tabs themselves are linked by. */
watch(() => route.query.tab, (tab) => {
  if (reviewsChanges.value && tab === 'history') onTabChange('history')
}, {immediate: true})
</script>

<template>
  <ViewContent
      :title="t('pages.members-changes.title')"
      :subtitle="t('pages.members-changes.subtitle')"
  >
    <div class="space-y-6">
      <TabBar v-if="tabs.length > 0" :tabs="tabs" linked :model-value="activeTab" @update:model-value="onTabChange"/>

      <FailureAlert :failure="failure ?? acknowledgeFailure"/>

      <FieldSuggestionsPanel v-if="activeTab === 'pending'" @listed="waitingSuggestions = $event"/>
      <EmptyState v-if="!reviewsChanges && waitingSuggestions === 0" data-testid="no-suggestions">
        {{ t('memberChanges.suggestions.none') }}
      </EmptyState>

      <NameRequestsPanel v-if="activeTab === 'pending' && hasPermission(StationPermission.MEMBER_CHANGES)"/>

      <PendingTabContent
          v-if="activeTab === 'pending' && reviewsChanges"
          v-model:acknowledge-comment="acknowledgeComment"
          :loading="loading"
          :summaries="summaries"
          :expanded-member-id="expandedMemberId"
          :member-changes="memberChanges"
          :loading-changes="loadingChanges"
          :acknowledging="acknowledging"
          :show-comment-for-change-id="showCommentForChangeId"
          :is-acknowledged-by-me="isAcknowledgedByMe"
          :format-date="formatDateTime"
          @toggle="toggleMember"
          @acknowledge-all="acknowledgeAllForMember"
          @acknowledge-one="acknowledgeChange"
          @toggle-comment="toggleComment"
          @go-to-detail="goToDetail"
      />

      <HistoryTabContent
          v-if="activeTab === 'history'"
          :loading="loadingHistory"
          :changes="historyChanges"
          :offset="historyOffset"
          :limit="historyLimit"
          :total="historyTotal"
          :page="historyPage()"
          :total-pages="historyTotalPages()"
          :format-date="formatDateTime"
          @prev="historyPrevPage"
          @next="historyNextPage"
      />
    </div>
  </ViewContent>
</template>
