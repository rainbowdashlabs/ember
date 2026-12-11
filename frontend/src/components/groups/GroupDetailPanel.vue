/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Spinner from '@/components/feedback/Spinner.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PermissionPicker from '@/components/input/PermissionPicker.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import GroupMembersTab from './GroupMembersTab.vue'
import type {AssignableMember} from '@/composables/useGroupsConfig'
import type {PermissionGrant} from '@/composables/usePermissionTree'
import type {GroupRow} from '@/util/groupRules'
import type {MemberOption} from '@/components/input/select/memberOption'
import {useGroupsCapabilities} from '@/composables/useGroupsConfig'
import {useModelProxy} from '@/composables/useModelProxy'

const {t} = useI18n()

const props = defineProps<{
  selectedGroup: GroupRow
  groupLoading: boolean
  sortedGroupMembers: AssignableMember[]
  availableMembers: MemberOption[]
  /** The kinds of member still on offer, for the filter beside the search. */
  offeredUserTypes: string[]
  groupRoles: PermissionGrant[]
  allRoles: PermissionGrant[]
  groupRoleIds: Set<number>
  canEditRoles: boolean
  /** Whether a rule decides the members, so they are shown but not changed by hand. */
  membersLocked?: boolean
}>()

const emit = defineEmits<{
  'add-member': [memberId: number]
  'remove-member': [memberId: number]
  'update:groupRoleIds': [ids: Set<number>]
}>()


/** A group that grants nothing has one tab, and one tab is no tab bar at all. */
const capabilities = useGroupsCapabilities()

const detailTab = ref('members')
const detailTabs = computed(() => [
  {key: 'members', label: t('memberGroups.tabMembers')},
  ...(capabilities.hasPermissions ? [{key: 'permissions', label: t('memberGroups.tabPermissions')}] : []),
])

const roleIdsModel = useModelProxy(() => props.groupRoleIds, emit, 'groupRoleIds')
</script>

<template>
  <div class="space-y-4">
    <SubHeader>{{ selectedGroup.name }}</SubHeader>

    <Spinner v-if="groupLoading" size="md"/>

    <template v-if="!groupLoading">
      <TabBar v-if="detailTabs.length > 1" v-model="detailTab" :tabs="detailTabs"/>

      <template v-if="detailTab === 'members'">
        <slot name="members-source"/>
        <GroupMembersTab
            :sorted-group-members="sortedGroupMembers"
            :available-members="availableMembers"
            :offered-user-types="offeredUserTypes"
            :locked="membersLocked"
            @add="(id) => emit('add-member', id)"
            @remove="(id) => emit('remove-member', id)"
        />
      </template>

      <template v-if="detailTab === 'permissions'">
        <div v-if="canEditRoles" class="space-y-2">
          <PermissionPicker v-model="roleIdsModel" :all-roles="allRoles" :scope="capabilities.permissionScope"/>
          <MutedText v-if="groupRoles.length === 0" size="sm">{{ t('memberGroups.noPermissions') }}</MutedText>
        </div>
        <MutedText v-else size="sm">{{ t('memberGroups.noPermissionAccess') }}</MutedText>
        <slot name="permissions-extra"/>
      </template>
    </template>
  </div>
</template>
