/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import PermissionPicker from '@/components/input/PermissionPicker.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {computed, ref} from 'vue'
import MemberGroupChips from '@/views/stationview/members/editview/MemberGroupChips.vue'
import {
  StationPermission,
  StationUserType,
  type MemberGroup,
  type MemberGroupSet,
  type Permission,
} from '@/api/generated/schema'
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import OneTimePasswordSheet from '@/components/onetimepassword/OneTimePasswordSheet.vue'
import {sampleSheet} from '@/views/helpcenter/adminview/accountshelp/sampleAccounts'

const {t} = useI18n()

const activeTab = ref('profile')
const tabs = [
  {key: 'profile', label: t('memberEdit.tabProfile')},
  {key: 'permissions', label: t('memberEdit.tabPermissions')},
  {key: 'relations', label: t('memberEdit.tabRelations')},
  {key: 'notes', label: t('memberEdit.tabNotes')},
]

const dummyUserType = ref('MEMBER')
const dummyRoles: Permission[] = [
  {id: 1, permission: 'ATTENDANCE_MANAGER'},
  {id: 2, permission: 'INVENTORY_READ'},
]
const dummySelected = new Set([1])

const dummySets = computed<MemberGroupSet[]>(() => [{id: 1, stationId: '', name: t('helpCenter.sample.groups.levels')}])
const dummyGroups = computed<MemberGroup[]>(() => [
  {id: 1, stationId: '', name: t('helpCenter.sample.groups.beginners'), color: null, position: 0, groupSetId: 1, userTypes: []},
  {id: 2, stationId: '', name: t('helpCenter.sample.groups.advancedPlural'), color: null, position: 1, groupSetId: 1, userTypes: []},
  {id: 3, stationId: '', name: t('helpCenter.sample.groups.competitionGroup'), color: null, position: 2, groupSetId: null, userTypes: []},
  {
    id: 4, stationId: '', name: t('helpCenter.sample.groups.supervisors'), color: null, position: 3, groupSetId: null,
    userTypes: [StationUserType.TEAM, StationUserType.MANAGER],
  },
])
const dummyGroupIds = new Set([1, 3])
</script>

<template>
  <HelpArticle :title="t('helpCenter.membersEdit.title')" :subtitle="t('helpCenter.membersEdit.subtitle')">
    <HelpSection :title="t('helpCenter.membersEdit.whatShown')">
      <p>{{ t('helpCenter.membersEdit.whatShownText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.exampleTitle')">
      <SecondaryButton :icon="['fas', 'chevron-left']">
        {{ t('memberEdit.back') }}
      </SecondaryButton>
      <SectionHeader class="mt-3">{{ t('helpCenter.sample.people.maxMustermann') }}</SectionHeader>

      <TabBar :model-value="activeTab" :tabs="tabs" class="mt-3"/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.accountTitle')">
      <p>{{ t('helpCenter.membersEdit.accountText') }}</p>
      <p>{{ t('helpCenter.membersEdit.usernameText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.fieldsTitle')">
      <p>{{ t('helpCenter.membersEdit.fieldsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.caretakerTitle')">
      <p>{{ t('helpCenter.membersEdit.caretakerText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.permissionsTitle')">
      <p>{{ t('helpCenter.membersEdit.permissionsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.permissionsExampleTitle')">
      <NeutralContainer class="space-y-4">
        <div class="space-y-2">
          <SubHeader>{{ t('memberEdit.userType') }}</SubHeader>
          <SelectInput :model-value="dummyUserType" class="w-full sm:w-64">
            <option value="MANAGER">{{ t('memberEdit.userTypeManager') }}</option>
            <option value="TEAM">{{ t('memberEdit.userTypeTeam') }}</option>
            <option value="GUARDIAN">{{ t('memberEdit.userTypeGuardian') }}</option>
            <option value="MEMBER">{{ t('memberEdit.userTypeMember') }}</option>
            <option value="TRIAL">{{ t('memberEdit.userTypeTrial') }}</option>
          </SelectInput>
        </div>

        <div class="space-y-2">
          <SubHeader>{{ t('memberEdit.groups') }}</SubHeader>
          <MemberGroupChips :groups="dummyGroups" :sets="dummySets" :selected="dummyGroupIds" :user-type="dummyUserType"/>
        </div>

        <div class="space-y-2">
          <SubHeader>{{ t('userTags.title') }}</SubHeader>
          <div class="flex flex-wrap gap-2">
            <InfoBadge>{{ t('helpCenter.sample.groups.firstAiders') }}</InfoBadge>
            <InfoBadge class="opacity-50">{{ t('helpCenter.sample.groups.drivers') }}</InfoBadge>
          </div>
        </div>

        <div class="space-y-2">
          <SubHeader>{{ t('memberEdit.permissions') }}</SubHeader>
          <PermissionPicker :model-value="dummySelected" :all-roles="dummyRoles"/>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.groupsTitle')">
      <p>{{ t('helpCenter.membersEdit.groupsText') }}</p>
      <p>{{ t('helpCenter.membersEdit.groupSetText') }}</p>
      <p>{{ t('helpCenter.membersEdit.groupBoundText') }}</p>
      <p>{{ t('helpCenter.membersEdit.groupRuleText') }}</p>
      <p>{{ t('helpCenter.membersEdit.typeChangeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.relationsTitle')">
      <p>{{ t('helpCenter.membersEdit.relationsText') }}</p>
      <p>{{ t('helpCenter.membersEdit.guardianOrderText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.relationsExampleTitle')">
      <NeutralContainer class="space-y-3">
        <SubHeader>{{ t('memberEdit.relations.guardians') }}</SubHeader>
        <div class="rounded-lg px-3 py-2 bg-bg-light-accent/30 dark:bg-bg-dark-accent/30 flex items-center justify-between">
          <span class="text-sm font-medium">{{ t('helpCenter.sample.people.petraMustermann') }}</span>
          <MutedText size="sm">petra@example.com</MutedText>
        </div>
        <SecondaryButton :icon="['fas', 'plus']">
          {{ t('memberEdit.relations.addGuardian') }}
        </SecondaryButton>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersEdit.notesTitle')">
      <p>{{ t('helpCenter.membersEdit.notesText') }}</p>
    </HelpSection>

    <HelpPermissionGuard
        :permissions="[StationPermission.STATION_ADMINISTRATOR]"
        :label="t('helpCenter.permissionLabel.stationAdministrator')"
    >
      <HelpSection :title="t('helpCenter.membersEdit.oneTimePasswordTitle')">
        <p>{{ t('helpCenter.membersEdit.oneTimePasswordText') }}</p>
        <p>{{ t('helpCenter.membersEdit.oneTimePasswordEffects') }}</p>
        <p>{{ t('helpCenter.membersEdit.oneTimePasswordAlone') }}</p>
        <NeutralContainer class="space-y-4">
          <SecondaryButton :icon="['fas', 'key']">{{ t('oneTimePassword.action') }}</SecondaryButton>
          <OneTimePasswordSheet :sheet="sampleSheet(t)"/>
        </NeutralContainer>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.membersEdit.formerTitle')">
      <p>{{ t('helpCenter.membersEdit.formerText') }}</p>
      <ErrorButton :icon="['fas', 'user-slash']" class="mt-2">
        {{ t('memberDetail.markFormer') }}
      </ErrorButton>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.membersEdit.tip') }}</HelpTip>
  </HelpArticle>
</template>
