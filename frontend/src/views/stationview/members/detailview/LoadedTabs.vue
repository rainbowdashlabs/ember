/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import NoteEditor from '@/components/comment/NoteEditor.vue'
import AbsencesTab from './AbsencesTab.vue'
import ProfileTab from './ProfileTab.vue'
import CaredProfileTab from './CaredProfileTab.vue'
import type {CaredTabKind} from './caredTab'
import PermissionsTab from './PermissionsTab.vue'
import MemberRelationsPanel from '../relations/MemberRelationsPanel.vue'
import InventoryTab from './InventoryTab.vue'
import DocumentsTab from './DocumentsTab.vue'
import PartyFinancePanel from '@/components/finance/PartyFinancePanel.vue'
import type { ChangeEntry } from '@/api/profileFieldChanges'
import type { ProfileQuestion } from '@/api/profileFields'
import type {
  MemberGroup,
  MemberRequirements,
  MemberWithName,
  MyInventoryItem,
  Permission,
  UserTag,
} from '@/api/generated/schema'

const props = defineProps<{
  member: MemberWithName
  memberId: number
  currentMemberId: number
  tabs: { key: string; label: string }[]
  /** How the tab of looked-after fields stands, if there is one. */
  caredTab: CaredTabKind
  /** Whether the reader is the member or acts for them, and so reaches the whole profile. */
  readerActsFor: boolean
  applicableFields: ProfileQuestion[]
  changes: ChangeEntry[]
  showChangeHistory: boolean
  getFieldValue: (fieldId: number) => unknown
  memberUserType: string
  memberPermissions: Permission[]
  memberGroupList: MemberGroup[]
  memberTagList: UserTag[]
  showGuardians: boolean
  showManaged: boolean
  managers: MemberWithName[]
  managedMembers: MemberWithName[]
  availableManagers: MemberWithName[]
  availableManaged: MemberWithName[]
  allMembers: MemberWithName[]
  fields: ProfileQuestion[]
  canEdit: boolean
  memberDisplayName: (m: MemberWithName) => string
  getManagerFields: (id: number) => ProfileQuestion[]
  getManagerFieldValue: (mgrId: number, fieldId: number) => unknown
  memberInventory: MyInventoryItem[]
  memberRequirements: MemberRequirements
  canAssignInventory: boolean
  canExchangeInventory: boolean
  canReturnEverything: boolean
}>()

defineEmits<{
  'reload-changes': []
  /** Answers were written on the tab of looked-after fields. */
  'answers-saved': []
  'link-manager': [id: number]
  'remove-manager': [id: number]
  'reorder-managers': [fromIndex: number, toIndex: number]
  'create-manager': [data: { firstName: string; lastName: string; email: string }]
  'link-managed': [id: number]
  'remove-managed': [id: number]
  'hand-out': [itemId: number]
  'plan-hand-out': [itemId: number, inventoryId: number]
  'hand-out-new': [inventoryId: number, sizeId: number | null]
  'request-exchange': [item: MyInventoryItem]
  unassign: [item: MyInventoryItem]
  reassign: [item: MyInventoryItem]
  'inventory-changed': []
}>()

const activeTab = ref(props.tabs[0]?.key ?? '')
</script>

<template>
  <SubHeader>{{ memberDisplayName(member) }}</SubHeader>
  <p v-if="member.email" class="text-sm text-(--text-muted)">{{ member.email }}</p>

  <TabBar v-model="activeTab" :tabs="tabs" linked />

  <ProfileTab
    v-if="activeTab === 'profile'"
    :applicable-fields="applicableFields" :member-id="memberId" :join-date="member.joinDate"
    :current-member-id="currentMemberId" :changes="changes"
    :show-change-history="showChangeHistory" :get-field-value="getFieldValue"
    @reload="$emit('reload-changes')"
  />

  <CaredProfileTab
    v-if="activeTab === 'cared' && caredTab"
    :member-id="memberId" :kind="caredTab" :acts-for="readerActsFor"
    @saved="$emit('answers-saved')"
  />

  <PermissionsTab
    v-if="activeTab === 'permissions'"
    :member-user-type="memberUserType" :member-permissions="memberPermissions"
    :member-group-list="memberGroupList" :member-tag-list="memberTagList"
  />

  <MemberRelationsPanel
    v-if="activeTab === 'relations'"
    :show-guardians="showGuardians" :show-managed="showManaged"
    :managers="managers" :managed-members="managedMembers"
    :available-managers="availableManagers" :available-managed="availableManaged"
    :fields="fields"
    :can-edit="canEdit" :member-display-name="memberDisplayName"
    :get-manager-fields="getManagerFields" :get-manager-field-value="getManagerFieldValue"
    @link-manager="$emit('link-manager', $event)"
    @remove-manager="$emit('remove-manager', $event)"
    @reorder-managers="(from, to) => $emit('reorder-managers', from, to)"
    @create-manager="$emit('create-manager', $event)"
    @link-managed="$emit('link-managed', $event)"
    @remove-managed="$emit('remove-managed', $event)"
  />

  <AbsencesTab v-if="activeTab === 'absences'" :member-id="memberId" />

  <InventoryTab
    v-if="activeTab === 'inventory'"
    :member-id="memberId"
    :member-name="memberDisplayName(member)"
    :member-inventory="memberInventory"
    :member-requirements="memberRequirements"
    :can-assign="canAssignInventory"
    :can-manage-inventory="canExchangeInventory"
    :can-return-everything="canReturnEverything"
    @request-exchange="$emit('request-exchange', $event)"
    @unassign="$emit('unassign', $event)"
    @reassign="$emit('reassign', $event)"
    @hand-out="$emit('hand-out', $event)"
    @plan-hand-out="(itemId, inventoryId) => $emit('plan-hand-out', itemId, inventoryId)"
    @hand-out-new="(inventoryId, sizeId) => $emit('hand-out-new', inventoryId, sizeId)"
    @changed="$emit('inventory-changed')"
  />

  <DocumentsTab
    v-if="activeTab === 'documents'"
    :member-id="memberId"
    :all-members="allMembers"
  />

  <PartyFinancePanel v-if="activeTab === 'finance'" :party="{kind: 'member', id: memberId}"/>

  <NeutralContainer v-if="activeTab === 'notes'">
    <NoteEditor :entity-type="'MEMBER'" :entity-id="memberId"/>
  </NeutralContainer>
</template>
