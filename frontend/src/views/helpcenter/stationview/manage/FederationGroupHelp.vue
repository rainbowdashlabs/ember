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
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import GroupHeader from '@/views/stationview/manage/federationgroupview/GroupHeader.vue'
import GroupMembers from '@/views/stationview/manage/federationgroupview/GroupMembers.vue'
import GroupManagersHelp from './federationgrouphelp/GroupManagersHelp.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import {sampleGroup, sampleMembers} from '../federationGroupSamples'
import {GroupRole, StationPermission} from '@/api/generated/schema'

const {t} = useI18n()

const group = {
  ...sampleGroup(t, GroupRole.MANAGER),
  handover: {stationName: t('helpCenter.sample.stations.north'), since: '2026-11-20T10:00:00Z'},
}
const members = sampleMembers(t)
const menuMember = members.find(member => member.role === GroupRole.MEMBER && !member.notPaired)
</script>

<template>
  <HelpArticle :title="t('helpCenter.federationGroup.title')" :subtitle="t('helpCenter.federationGroup.subtitle')">
    <HelpSection :title="t('helpCenter.federationGroup.whatIs')">
      <p>{{ t('helpCenter.federationGroup.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.headerExampleTitle')">
      <NeutralContainer>
        <GroupHeader :group="group"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.membersTitle')">
      <p>{{ t('helpCenter.federationGroup.membersText') }}</p>
      <p>{{ t('helpCenter.federationGroup.membersText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.membersExampleTitle')">
      <NeutralContainer class="space-y-2">
        <SectionHeader>{{ t('federationGroups.members') }}</SectionHeader>
        <GroupMembers :members="members" :can-act="false" :manages="false"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.memberMenuTitle')">
      <p>{{ t('helpCenter.federationGroup.memberMenuText') }}</p>
      <NeutralContainer class="space-y-2" data-testid="member-menu-sample">
        <p class="font-medium">{{ menuMember?.stationName }}</p>
        <div class="rounded-lg border border-(--border) py-1 max-w-xs">
          <DropdownMenuItem :icon="['fas', 'link-slash']">{{ t('federationGroups.doNotPair') }}</DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'crown']">{{ t('federationGroups.makeManager') }}</DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'user-minus']" destructive>{{ t('federationGroups.remove') }}</DropdownMenuItem>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.STATION_FEDERATION]" :label="t('helpCenter.federationGroup.everyMemberTitle')">
      <HelpSection :title="t('helpCenter.federationGroup.everyMemberTitle')">
        <p>{{ t('helpCenter.federationGroup.everyMemberText') }}</p>
        <p>{{ t('helpCenter.federationGroup.everyMemberText2') }}</p>
      </HelpSection>

      <HelpSection :title="t('helpCenter.federationGroup.leaveTitle')">
        <p>{{ t('helpCenter.federationGroup.leaveText') }}</p>
      </HelpSection>

      <GroupManagersHelp :group="group"/>
    </HelpPermissionGuard>

    <HelpTip>{{ t('helpCenter.federationGroup.tip') }}</HelpTip>
  </HelpArticle>
</template>
