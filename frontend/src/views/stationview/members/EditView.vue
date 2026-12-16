/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MemberEditTabs from './editview/MemberEditTabs.vue'
import MemberAccessActions from './editview/MemberAccessActions.vue'
import CaredEditView from './editview/CaredEditView.vue'
import type {MemberEditData} from './editview/types'
import {memberDisplayName} from './listview/useMemberData'
import {
  StationUserType,
  type MemberGroup,
  type MemberGroupSet,
  type MemberWithName,
  type Permission,
  type UserTag,
} from '@/api/generated/schema'
import {profileFields, stationMembers, memberGroups, groupSets, userTags} from '@/api'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {useProfileAnswers} from '@/composables/useProfileAnswers'
import {stationManagerAnswers} from '@/composables/profileAnswerPorts'

const {t} = useI18n()
const route = useRoute()
const router = useRouter()

const memberId = computed(() => Number(route.params.id))
const {canEditMemberAccounts} = useSession()
/**
 * Whether the reader comes as somebody whose groups look after some of the member's answers rather than as the
 * member management. They change those answers and reach nothing else of the member.
 */
const caresOnly = !canEditMemberAccounts()

const member = ref<MemberWithName | null>(null)
const answers = useProfileAnswers(stationManagerAnswers)
const allRoles = ref<Permission[]>([])
const allGroups = ref<MemberGroup[]>([])
const allSets = ref<MemberGroupSet[]>([])
const allTags = ref<UserTag[]>([])
const editRoleIds = ref<Set<number>>(new Set())
const editGroupIds = ref<Set<number>>(new Set())
const editTagIds = ref<Set<number>>(new Set())
const typeLockedPermissions = ref<Map<string, string>>(new Map())
const groupLockedPermissions = ref<Map<string, string>>(new Map())
const lockedPermissions = computed(() => new Map([...groupLockedPermissions.value, ...typeLockedPermissions.value]))
const editUserType = ref('')

const allMembers = ref<MemberWithName[]>([])

const editData = computed<MemberEditData>(() => ({
  answers,
  allRoles: allRoles.value,
  allGroups: allGroups.value,
  allSets: allSets.value,
  allTags: allTags.value,
  allMembers: allMembers.value,
  userType: editUserType.value,
  roleIds: editRoleIds.value,
  groupIds: editGroupIds.value,
  tagIds: editTagIds.value,
  lockedPermissions: lockedPermissions.value,
}))

/**
 * Whose profile is being changed, at the head of the page: "Mitglied bearbeiten" is the same line
 * above every one of them, and it is what the tab, the history and a bookmark end up carrying. The
 * plain wording stands until the member has arrived, and where they could not be fetched at all.
 */
const pageTitle = computed(() => (member.value
  ? t('pages.members-edit.titleNamed', {name: memberDisplayName(member.value)})
  : t('pages.members-edit.title')))

async function loadTypePermissions(userType: string) {
  try {
    const effective = await stationMembers.getEffectiveUserTypePermissions(userType)
    typeLockedPermissions.value = new Map(effective.map(p => [p, t('permissions.grantedByUserType')]))
  } catch {
    typeLockedPermissions.value = new Map()
  }
}

async function loadGroupPermissions(groupIds: Set<number>) {
  try {
    const groups = allGroups.value.filter(g => groupIds.has(g.id))
    const grants = await Promise.all(groups.map(g => memberGroups.getGroupPermissions(g.id)))
    const map = new Map<string, string>()
    groups.forEach((group, i) => {
      for (const grant of grants[i] ?? []) {
        if (!map.has(grant.permission)) map.set(grant.permission, t('permissions.grantedByGroup', {name: group.name}))
      }
    })
    groupLockedPermissions.value = map
  } catch {
    groupLockedPermissions.value = new Map()
  }
}

async function onGroupsChanged(groupIds: Set<number>) {
  editGroupIds.value = groupIds
  await loadGroupPermissions(groupIds)
}

async function onUserTypeChanged(userType: string) {
  editUserType.value = userType
  await loadTypePermissions(userType)
  answers.reask(await profileFields.getMemberFields(memberId.value))
}

/**
 * Everything the page shows, fetched before any of it is put on screen.
 *
 * <p>Whether the member may be marked former, the gear they still hold among it, comes from the
 * server's own check when the dialog opens, never from a list fetched here. Somebody who only looks after some
 * answers gets the member's name here and nothing the member management reads; their form loads on its own.
 */
const {loading, failure} = useAsyncLoader(async () => {
  if (caresOnly) {
    member.value = (await stationMembers.listMembers()).find(m => m.id === memberId.value) ?? null
    return
  }
  const [allFields, allMembers_, roles, memberData, memberPermissions, profileValues, groups, sets, tags, mGroups, mTags] = await Promise.all([
    profileFields.getMemberFields(memberId.value),
    stationMembers.listMembers(),
    stationMembers.listAllPermissions(),
    stationMembers.getMember(memberId.value),
    stationMembers.getPermissions(memberId.value),
    profileFields.getValues(memberId.value),
    memberGroups.listGroups(),
    groupSets.listSets(),
    userTags.listTags(),
    memberGroups.getMemberGroups(memberId.value),
    userTags.getMemberTags(memberId.value),
  ])
  allMembers.value = allMembers_
  allRoles.value = roles
  allGroups.value = groups
  allSets.value = sets
  allTags.value = tags
  editGroupIds.value = new Set(mGroups.map(g => g.id))
  editTagIds.value = new Set(mTags.map(t => t.id))
  member.value = allMembers_.find(m => m.id === memberId.value) ?? null
  editUserType.value = memberData.userType ?? StationUserType.MEMBER
  editRoleIds.value = new Set(memberPermissions.map(r => r.id))
  await Promise.all([loadTypePermissions(editUserType.value), loadGroupPermissions(editGroupIds.value)])

  answers.apply({fields: allFields, values: profileValues})
})

function goBack() {
  router.push({name: 'members-list'})
}
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.members-edit.subtitle')"
  >
    <div class="space-y-6">
      <SecondaryButton :icon="['fas', 'chevron-left']" @click="goBack">
        {{ t('memberEdit.back') }}
      </SecondaryButton>

      <Spinner v-if="loading" size="lg"/>
      <FailureAlert :failure="failure"/>

      <template v-if="!loading && member">
        <SectionHeader>{{ member.name || member.email }}</SectionHeader>

        <CaredEditView v-if="caresOnly" :member-id="memberId"/>

        <MemberEditTabs
            v-else
            :member="member"
            :member-id="memberId"
            :data="editData"
            @user-type-changed="onUserTypeChanged"
            @groups-changed="onGroupsChanged"
        />

        <MemberAccessActions v-if="!caresOnly && member.accountId" :member="member"/>
      </template>
    </div>
  </ViewContent>
</template>
