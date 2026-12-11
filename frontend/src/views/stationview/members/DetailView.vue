/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Alert from '@/components/feedback/Alert.vue'
import DetailModals from './detailview/DetailModals.vue'
import DetailHeader from './detailview/DetailHeader.vue'
import DetailStatus from './detailview/DetailStatus.vue'
import {actsFor, caredTabKind, leavesOpen} from './detailview/caredTab'
import LoadedTabs from './detailview/LoadedTabs.vue'
import MemberLinkPanel from './detailview/MemberLinkPanel.vue'
import TakeBackModal from '@/components/inventory/TakeBackModal.vue'
import { useTakeBack } from '@/composables/useTakeBack'
import { useMemberProfileFields } from './detailview/useMemberProfileFields'
import { useMemberManagers } from './relations/useMemberManagers'
import { useManagedMembers } from './relations/useManagedMembers'
import { useMemberInventory } from './detailview/useMemberInventory'
import { useMemberLifecycle } from './detailview/useMemberLifecycle'
import { memberDisplayName } from './listview/useMemberData'
import type { ChangeEntry } from '@/api/profileFieldChanges'
import { canHaveGuardians, looksAfterMembers, relationsTabLabel } from './relations/relationSides'
import {StationModule, StationPermission, type MemberGroup, type MemberWithName, type MyInventoryItem, type Permission, type UserTag} from '@/api/generated/schema'
import { managedMembers as managedMembersApi, memberGroups, profileFieldChanges, profileFields, stationMembers, userTags } from '@/api'
import { useSession } from '@/composables/useSession'
import { opensPartyFinances } from '@/components/finance/party/partyRef'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { describeFailure } from '@/util/failure'

const { t } = useI18n()
const route = useRoute()

const { sessionInfo, hasPermission, isGuardian, canManageInventory, isModuleEnabled, canEditMemberAccounts, canManageMembers } = useSession()
const canEdit = computed(() => canEditMemberAccounts())
const mayMarkFormer = computed(() => canEdit.value && canManageMembers())
const canReadMembers = computed(() => hasPermission(StationPermission.MEMBER_READ))
/** Whether the reader sees who the member is and only the fields their groups look after. */
const listsOnly = computed(() => !canReadMembers.value && hasPermission(StationPermission.MEMBER_LIST))
/**
 * Whether a reader of the register who may not edit members writes some of this member's answers, which they
 * do where a group of theirs looks after a field with writing.
 */
const writesCaredFields = ref(false)
/** The members in the reader's care, whose profiles they reach whole. */
const wardIds = ref<number[]>([])
const readerActsFor = computed(() => actsFor(memberId.value, currentMemberId.value, wardIds.value))
const canReadDocuments = computed(() => hasPermission(StationPermission.DOCUMENT_READ_MEMBER))
const inventoryEnabled = computed(() => isModuleEnabled(StationModule.INVENTORY))
const canReadInventory = computed(() => inventoryEnabled.value && hasPermission(StationPermission.INVENTORY_READ))
const canAssignInventory = computed(() => canReadInventory.value
    && (hasPermission(StationPermission.INVENTORY_ASSIGN) || hasPermission(StationPermission.INVENTORY_EDIT)))
const canExchangeInventory = computed(() => canReadInventory.value && canManageInventory())
const canReturnEverything = computed(() => canReadInventory.value && hasPermission(StationPermission.INVENTORY_MANAGER))
/** Whether the reader keeps the books of an account or a fund or sorts the reimbursements, which the finance tab takes. */
const readsFinances = computed(() => canReadMembers.value && isModuleEnabled(StationModule.FINANCE)
  && opensPartyFinances(sessionInfo.value?.finance))

const memberId = computed(() => Number(route.params.id))
const currentMemberId = computed(() => sessionInfo.value?.member?.id ?? 0)
const showChangeHistory = computed(() => hasPermission(StationPermission.MEMBER_CHANGES) || isGuardian())

const member = ref<MemberWithName | null>(null)
const memberUserType = ref<string>('')
const allMembers = ref<MemberWithName[]>([])
const changes = ref<ChangeEntry[]>([])
const memberPermissions = ref<Permission[]>([])
const memberGroupList = ref<MemberGroup[]>([])
const memberTagList = ref<UserTag[]>([])

const modalsRef = ref<InstanceType<typeof DetailModals> | null>(null)

const { loading, failure } = useAsyncLoader(loadDetail)

const {
  fields, applicableFields, fieldsForUserType, getFieldValue, setValues, loadAudiences,
} = useMemberProfileFields(memberUserType)

const {
  managers,
  availableManagers,
  getManagerFields,
  getManagerFieldValue,
  loadDetails: loadRelationDetails,
  linkManager,
  removeManager,
  reorderManagers,
  createManager,
} = useMemberManagers(memberId, allMembers, fieldsForUserType, failure)

const {managedMembers, availableManaged, linkManaged, removeManaged} =
    useManagedMembers(memberId, allMembers, failure, loadRelationDetails)

const {
  items: memberInventory,
  requirements: memberRequirements,
  load: loadMemberInventory,
  assignItem,
  planHandOut,
  handOutNewItem,
  unassignItem,
  reassignItem,
} = useMemberInventory(memberId, failure)
const takeBack = useTakeBack<MyInventoryItem>((item, backToLastBox) => unassignItem(item, backToLastBox))
const { show: confirmingTakeBack, target: takeBackTarget, confirm: confirmTakeBack } = takeBack

const {
  formerSuccess,
  deleteSuccess,
  formerCheck,
  formerCheckFailure,
  loadFormerCheck,
  canMarkFormer,
  markingFormer,
  formerFailure,
  markFormer,
  deletingMember,
  deleteFailure,
  deleteMember,
} = useMemberLifecycle(memberId, member, mayMarkFormer, failure)

/**
 * The tabs the viewer may open, each behind the right its data needs.
 *
 * <p>The page stands as long as one of them is left, so somebody who keeps the gear but may not read
 * profiles still reaches a member's equipment here, with that one tab.
 */
const tabs = computed(() => {
  const t_: { key: string; label: string }[] = []
  if (canReadMembers.value) {
    t_.push(
      { key: 'profile', label: t('memberDetail.tabProfile') },
      { key: 'permissions', label: t('memberDetail.tabPermissions') },
      { key: 'relations', label: relationsLabel.value },
    )
  }
  const cared = caredTabKind(listsOnly.value, writesCaredFields.value)
  if (cared) {
    t_.push({ key: 'cared', label: cared === 'profile' ? t('memberDetail.tabProfile') : t('memberDetail.tabCared') })
  }
  if (canReadDocuments.value) {
    t_.push({ key: 'documents', label: t('memberDetail.tabDocuments') })
  }
  if (canEdit.value) {
    t_.push({ key: 'absences', label: t('memberDetail.tabAbsences') })
  }
  if (canReadInventory.value) {
    t_.push({ key: 'inventory', label: t('memberDetail.tabInventory') })
  }
  if (readsFinances.value) {
    t_.push({ key: 'finance', label: t('memberDetail.tabFinance') })
  }
  if (hasPermission(StationPermission.MEMBER_NOTES)) {
    t_.push({ key: 'notes', label: t('memberDetail.tabNotes') })
  }
  return t_
})

const showGuardians = computed(() => canHaveGuardians(memberUserType.value))

const managesMembers = computed(() => looksAfterMembers(memberUserType.value, managedMembers.value.length))

const relationsLabel = computed(() => relationsTabLabel(t, memberUserType.value, managedMembers.value.length))

/**
 * The person's own name at the head of the page, and nothing besides: it is what makes the tab,
 * the history and a bookmark worth reading. The word "Mitglied" stands there until the member has
 * arrived, and where they could not be fetched at all.
 */
const pageTitle = computed(() =>
  member.value ? memberDisplayName(member.value) : t('pages.members-detail.title'))

/**
 * Reads the record of what has been changed about this member.
 *
 * <p>Reported when it fails, because an empty history reads as a profile nobody has ever touched,
 * which on a page whose whole point is who changed what is the opposite of no answer.
 */
async function loadChanges() {
  try {
    changes.value = await profileFieldChanges.getChanges(memberId.value)
  } catch (e) {
    changes.value = []
    failure.value = {...describeFailure(e, t), message: t('memberDetail.changesUnreadable')}
  }
}

/**
 * Reads the member and what each visible tab shows, and nothing a hidden tab would.
 *
 * <p>The name comes from the station's member list, which the inventory rights may read as well as the
 * member rights; everything only the profile, permission and relation tabs show waits for the right to
 * read members, so a refusal there cannot take the rest of the page with it.
 */
async function loadDetail() {
  if (tabs.value.length === 0) return
  wardIds.value = isGuardian()
    ? (await managedMembersApi.listManaged().catch(() => [])).map(ward => ward.id)
    : []
  const allMems = await stationMembers.listMembers()
  allMembers.value = allMems
  member.value = allMems.find(m => m.id === memberId.value) ?? null
  if (canReadMembers.value) {
    await loadMemberRecord()
    await findCaredFields()
  }
  if (canReadInventory.value) {
    await loadMemberInventory()
  }
}

/**
 * Finds out whether a reader of the register who may not edit members still writes some answers of this member
 * through a group looking after them. Their own profile and those in their care are edited elsewhere.
 */
async function findCaredFields() {
  writesCaredFields.value = false
  if (canEdit.value || readerActsFor.value) return
  const form = await profileFields.getMemberFields(memberId.value).catch(() => [])
  writesCaredFields.value = leavesOpen(form)
}

/** Reads the answers again after they were written on the tab of looked-after fields, so the profile tab agrees. */
async function reloadAnswers() {
  if (!canReadMembers.value) return
  setValues(await profileFields.getValues(memberId.value))
}

/** Reads what the profile, permission and relation tabs show, all of it behind the right to read members. */
async function loadMemberRecord() {
  const [allFields, memberData, profileValues, mgrs, managed, perms, mGroups, mTags] = await Promise.all([
    profileFields.listFields(),
    stationMembers.getMember(memberId.value),
    profileFields.getValues(memberId.value),
    stationMembers.getManagers(memberId.value),
    stationMembers.getManaged(memberId.value),
    stationMembers.getPermissions(memberId.value),
    memberGroups.getMemberGroups(memberId.value),
    userTags.getMemberTags(memberId.value),
    loadAudiences(),
  ])
  fields.value = allFields
  memberUserType.value = memberData.userType ?? ''
  managers.value = mgrs
  managedMembers.value = managed
  memberPermissions.value = perms
  memberGroupList.value = mGroups
  memberTagList.value = mTags
  setValues(profileValues)
  await loadRelationDetails([...mgrs, ...managed])
  if (showChangeHistory.value) {
    await loadChanges()
  }
}

const loadedTabsProps = computed(() => ({
  member: member.value!,
  memberId: memberId.value,
  currentMemberId: currentMemberId.value,
  tabs: tabs.value,
  caredTab: caredTabKind(listsOnly.value, writesCaredFields.value),
  readerActsFor: readerActsFor.value,
  applicableFields: applicableFields.value,
  changes: changes.value,
  showChangeHistory: showChangeHistory.value,
  getFieldValue,
  memberUserType: memberUserType.value,
  memberPermissions: memberPermissions.value,
  memberGroupList: memberGroupList.value,
  memberTagList: memberTagList.value,
  showGuardians: showGuardians.value,
  showManaged: managesMembers.value,
  managers: managers.value,
  managedMembers: managedMembers.value,
  availableManagers: availableManagers.value,
  availableManaged: availableManaged.value,
  allMembers: allMembers.value,
  fields: fields.value,
  canEdit: canEdit.value,
  memberDisplayName,
  getManagerFields,
  getManagerFieldValue,
  memberInventory: memberInventory.value,
  memberRequirements: memberRequirements.value,
  canAssignInventory: canAssignInventory.value,
  canExchangeInventory: canExchangeInventory.value,
  canReturnEverything: canReturnEverything.value,
}))

const detailModalsProps = computed(() => ({
  memberDisplayName: member.value ? memberDisplayName(member.value) : '',
  canMarkFormer: canMarkFormer.value,
  formerCheck: formerCheck.value,
  formerCheckFailure: formerCheckFailure.value,
  markingFormer: markingFormer.value,
  deletingMember: deletingMember.value,
  allMembers: allMembers.value,
  memberId: memberId.value,
  memberDisplayNameFn: memberDisplayName,
}))

</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.members-detail.subtitle')"
  >
    <div class="space-y-6">
      <DetailHeader
        :member-id="memberId" :can-edit="canEdit"
        :former-success="formerSuccess" :delete-success="deleteSuccess"
        @open-former-modal="modalsRef?.openFormerModal()"
        @open-delete-modal="modalsRef?.openDeleteModal()"
      />

      <DetailStatus :nothing-visible="tabs.length === 0" :loading="loading" :failure="failure ?? formerFailure ?? deleteFailure"/>

      <MemberLinkPanel
        v-if="!loading && canReadMembers && member && !member.accountId && !member.formerAt"
        :member-id="memberId" :can-edit="canEdit"
      />

      <LoadedTabs
        v-if="!loading && member"
        v-bind="loadedTabsProps"
        @reload-changes="loadChanges"
        @answers-saved="reloadAnswers"
        @link-manager="linkManager"
        @remove-manager="removeManager"
        @reorder-managers="reorderManagers"
        @create-manager="createManager"
        @link-managed="linkManaged"
        @remove-managed="removeManaged"
        @hand-out="assignItem"
        @plan-hand-out="planHandOut"
        @hand-out-new="handOutNewItem"
        @request-exchange="modalsRef?.openExchangeModal($event)"
        @unassign="takeBack.request"
        @reassign="modalsRef?.openReassignModal($event)"
        @inventory-changed="loadMemberInventory"
      />

      <Alert v-if="formerSuccess" variant="success">{{ t('memberDetail.formerSuccess') }}</Alert>
      <Alert v-if="deleteSuccess" variant="success">{{ t('memberDetail.deleteSuccess') }}</Alert>

      <DetailModals
        ref="modalsRef"
        v-bind="detailModalsProps"
        @mark-former="markFormer"
        @check-former="loadFormerCheck"
        @delete-member="deleteMember"
        @reassign-item="reassignItem"
        @exchange-started="loadMemberInventory"
      />
      <TakeBackModal v-model="confirmingTakeBack" :piece="takeBackTarget" @confirm="confirmTakeBack"/>
    </div>
  </ViewContent>
</template>
