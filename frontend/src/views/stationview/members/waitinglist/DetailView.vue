/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DetailHeader from './detailview/DetailHeader.vue'
import LoadedSections from './detailview/LoadedSections.vue'
import CreateInviteModal from './detailview/CreateInviteModal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import TransitionConfirmModal from './detailview/TransitionConfirmModal.vue'
import InviteEntryModal from './detailview/InviteEntryModal.vue'
import type {
  MemberGroup,
  UserTag,
  WaitingList,
  WaitingListEntryWithScore,
  WaitingListField,
  WaitingListInvite,
} from '@/api/generated/schema'
import {StationPermission} from '@/api/generated/schema'
import { waitingList, memberGroups, userTags } from '@/api'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { markShownAsSeen } from './detailview/markShownAsSeen'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { useConfirmAction } from '@/composables/useConfirmAction'
import { useFlashMessage } from '@/composables/useFlashMessage'
import { describeFailure, type Failure } from '@/util/failure'
import { useListInvites } from './detailview/useListInvites'
import { useEntryTransitions } from './detailview/useEntryTransitions'
import { useEntryInvitation } from './detailview/useEntryInvitation'
import { useEntryDeletion } from './useEntryDeletion'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { hasPermission } = useSession()

const canManage = computed(() => hasPermission(StationPermission.WAITLIST_MANAGER))
const canEdit = computed(() => hasPermission(StationPermission.WAITLIST_EDIT))
const canAdd = computed(() => hasPermission(StationPermission.WAITLIST_ADD))
const canReadMembers = computed(() => hasPermission(StationPermission.MEMBER_READ))

const listId = computed(() => Number(route.params.id))

const list = ref<WaitingList | null>(null)
const entries = ref<WaitingListEntryWithScore[]>([])
const invites = ref<WaitingListInvite[]>([])
const fields = ref<WaitingListField[]>([])
const groups = ref<MemberGroup[]>([])
const tags = ref<UserTag[]>([])
const { message: success, flash } = useFlashMessage(3000)

const sortedEntries = computed(() =>
  [...entries.value].sort((a, b) => b.score - a.score),
)
const pendingEntries = computed(() =>
  sortedEntries.value.filter(e => e.entry.status === 'PENDING'),
)
const waitingEntries = computed(() =>
  sortedEntries.value.filter(e => e.entry.status === 'WAITING' || e.entry.status === 'INVITED'),
)
const testingEntries = computed(() =>
  sortedEntries.value.filter(e => e.entry.status === 'TESTING'),
)
const finishedEntries = computed(() =>
  sortedEntries.value.filter(e => e.entry.status === 'JOINED' || e.entry.status === 'WITHDRAWN'),
)

const visibleFieldIds = computed(() => new Set(list.value?.visibleFields ?? []))

/**
 * The list's own name at the head of the page, because a station keeps several of them and
 * "Warteliste" is the same word above each. The word stands there until the list has arrived, and
 * where it could not be fetched at all.
 */
const pageTitle = computed(() => list.value?.name || t('pages.waiting-list-detail.title'))

const entryGroups = computed(() => ({
  pending: pendingEntries.value,
  waiting: waitingEntries.value,
  testing: testingEntries.value,
  finished: finishedEntries.value,
}))

const permissions = computed(() => ({
  canManage: canManage.value,
  canEdit: canEdit.value,
  canAdd: canAdd.value,
  canReadMembers: canReadMembers.value,
}))

const sectionActions = computed(() => ({
  onListUpdated: handleListUpdated,
  onError: showFailure,
  onSuccess: showSuccessMessage,
  onApprove: transitions.approve,
  onReject: transitions.reject,
  onInvite: (id: number) => invitation.request(id),
  onOfferOtherDates: (id: number) => invitation.request(id, 'otherDates'),
  onBackToWaiting: transitions.backToWaiting,
  onMoveToTesting: transitions.moveToTesting,
  onMoveToJoined: transitions.moveToJoined,
  onWithdraw: transitions.withdraw,
  onNavigateToEntry: navigateToEntry,
  onDeleteEntry: requestDeleteEntry,
  onSetFields: setFieldsVisible,
  onAddEntry: navigateToCreateEntry,
  onCreateInvite: invite.openModal,
  onDeleteInvite: invite.remove,
  onCopyLink: invite.copyLink,
}))

const {loading, failure} = useAsyncLoader(async () => {
  const [listData, entryData, inviteData, fieldData, groupData, tagData] = await Promise.all([
    waitingList.getById(listId.value),
    waitingList.listEntries(listId.value),
    waitingList.listInvites(listId.value),
    waitingList.listFields(listId.value),
    memberGroups.listGroups(),
    userTags.listTags(),
  ])
  list.value = listData
  entries.value = entryData
  invites.value = inviteData
  fields.value = fieldData
  groups.value = groupData
  tags.value = tagData
  markShownAsSeen(listId.value, entryData)
})

const invite = useListInvites(listId, invites, failure, flash)
const transitions = useEntryTransitions(listId, entries, failure)
const invitation = useEntryInvitation(listId, entries, failure)

/** Shows or hides questions as columns for everybody on this list, written as one change. */
async function setFieldsVisible(fieldIds: number[], visible: boolean) {
  if (!list.value) return
  const current = new Set(list.value.visibleFields ?? [])
  for (const fieldId of fieldIds) {
    if (visible) current.add(fieldId)
    else current.delete(fieldId)
  }
  try {
    list.value = await waitingList.updateVisibleFields(listId.value, [...current])
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

function navigateToCreateEntry() {
  router.push({ name: 'waiting-list-create-entry', params: { id: listId.value } })
}

const {
  show: showDeleteEntryModal,
  message: deleteEntryMessage,
  request: requestDeleteEntry,
  confirm: confirmDeleteEntry,
} = useEntryDeletion(listId, failure, async () => {
  entries.value = await waitingList.listEntries(listId.value)
})

function navigateToEntry(entryId: number) {
  router.push({ name: 'waiting-list-entry', params: { id: listId.value, entryId } })
}

function navigateToFields() {
  router.push({ name: 'waiting-list-fields', params: { id: listId.value } })
}

function goBack() {
  router.push({ name: 'waiting-lists' })
}

const { running: deletingList, failure: deleteListFailure, run: deleteList } = useAsyncAction(async () => {
  failure.value = null
  await waitingList.deleteList(listId.value)
  router.push({ name: 'waiting-lists' })
})

const { show: showDeleteModal, request: requestDeleteList, confirm: confirmDeleteList } = useConfirmAction<true>({
  onConfirm: async () => { await deleteList() },
})

const actionFailure = computed(() =>
  invite.createFailure.value ?? transitions.failure.value ?? invitation.failure.value ?? deleteListFailure.value,
)

function handleListUpdated(updated: WaitingList) {
  list.value = updated
}

function showSuccessMessage(msg: string) {
  flash(msg)
}

function showFailure(reported: Failure) {
  failure.value = reported
}

</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.waiting-list-detail.subtitle')"
  >
    <div class="space-y-6">
      <DetailHeader
        :can-manage="canManage"
        @back="goBack"
        @manage-fields="navigateToFields"
        @delete-list="requestDeleteList(true)"
      />

      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure ?? actionFailure"/>
      <Alert v-if="success" variant="success">{{ success }}</Alert>

      <LoadedSections
        v-if="!loading && list"
        :list="list"
        :list-id="listId"
        :fields="fields"
        :groups="groups"
        :tags="tags"
        :invites="invites"
        :entry-groups="entryGroups"
        :visible-field-ids="visibleFieldIds"
        :permissions="permissions"
        :actions="sectionActions"
      />
    </div>

    <CreateInviteModal
      v-model="invite.showModal.value"
      v-model:max-uses="invite.maxUses.value"
      v-model:expires-at="invite.expiresAt.value"
      :creating="invite.creating.value"
      @submit="invite.create"
    />
    <ConfirmDeleteModal
      v-model="showDeleteModal"
      :title="t('waitingList.deleteListTitle')"
      :message="t('waitingList.deleteListConfirm', { name: list?.name })"
      :confirm-label="t('waitingList.deleteList')"
      :busy="deletingList"
      @confirm="confirmDeleteList"
    />
    <TransitionConfirmModal
      v-model:message="transitions.message.value"
      :pending="transitions.pending.value"
      :recipients="transitions.recipients.value"
      :can-confirm="transitions.canConfirm.value"
      :running="transitions.running.value"
      @cancel="transitions.pending.value = null"
      @confirm="transitions.confirm"
    />
    <InviteEntryModal
      v-model:dates="invitation.dates.value"
      v-model:message="invitation.message.value"
      :target="invitation.target.value"
      :mode="invitation.mode.value"
      :recipients="invitation.recipients.value"
      :can-send="invitation.canSend.value"
      :duplicate="invitation.duplicate.value"
      :running="invitation.running.value"
      @cancel="invitation.cancel"
      @confirm="invitation.confirm"
    />
    <ConfirmDeleteModal
      v-model="invite.confirmingRemove.value"
      :message="t('waitingList.deleteInviteConfirm')"
      @confirm="invite.confirmRemove"
    />
    <ConfirmDeleteModal
      v-model="showDeleteEntryModal"
      :title="t('waitingList.deleteEntryTitle')"
      :message="deleteEntryMessage"
      @confirm="confirmDeleteEntry"
    />
  </ViewContent>
</template>
