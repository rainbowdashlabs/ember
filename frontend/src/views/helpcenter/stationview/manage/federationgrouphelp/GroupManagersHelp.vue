/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import GroupRequests from '@/views/stationview/manage/federationgroupview/GroupRequests.vue'
import GroupInvites from '@/views/stationview/manage/federationgroupview/GroupInvites.vue'
import GroupBans from '@/views/stationview/manage/federationgroupview/GroupBans.vue'
import GroupSettingsPanel from '@/views/stationview/manage/federationgroupview/GroupSettingsPanel.vue'
import {sampleBans, sampleInvites, sampleRequests} from '../../federationGroupSamples'
import type {FederationGroupSummary} from '@/api/generated/schema'

/**
 * What the group page shows a managing station, for the help article: requests, invites, bans, the members' roles,
 * the settings with the logo, handing over and dissolving.
 */
defineProps<{
  group: FederationGroupSummary
}>()

const {t} = useI18n()

const requests = sampleRequests(t)
const bans = sampleBans(t)
</script>

<template>
  <div class="space-y-6">
    <HelpSection :title="t('helpCenter.federationGroup.managersTitle')">
      <p>{{ t('helpCenter.federationGroup.managersText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.requestsTitle')">
      <p>{{ t('helpCenter.federationGroup.requestsText') }}</p>
      <p>{{ t('helpCenter.federationGroup.requestsText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.membersManageTitle')">
      <p>{{ t('helpCenter.federationGroup.membersManageText') }}</p>
      <p>{{ t('helpCenter.federationGroup.membersManageText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.settingsTitle')">
      <p>{{ t('helpCenter.federationGroup.settingsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.handOverTitle')">
      <p>{{ t('helpCenter.federationGroup.handOverText') }}</p>
      <p>{{ t('helpCenter.federationGroup.handOverText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.dissolveTitle')">
      <p>{{ t('helpCenter.federationGroup.dissolveText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroup.managersExampleTitle')">
      <div class="space-y-4">
        <NeutralContainer class="space-y-2">
          <SectionHeader>{{ t('federationGroups.requests') }}</SectionHeader>
          <GroupRequests :requests="requests"/>
        </NeutralContainer>
        <NeutralContainer class="space-y-2">
          <SectionHeader>{{ t('federationGroups.invites') }}</SectionHeader>
          <GroupInvites :invites="sampleInvites" :issued="t('helpCenter.federationGroup.sample.invite')"/>
        </NeutralContainer>
        <NeutralContainer class="space-y-2">
          <SectionHeader>{{ t('federationGroups.bans') }}</SectionHeader>
          <GroupBans :bans="bans"/>
        </NeutralContainer>
        <NeutralContainer class="space-y-2">
          <SectionHeader>{{ t('federationGroups.settings') }}</SectionHeader>
          <GroupSettingsPanel :group="group" :hosted-here="true" :busy="true" :saved="0"/>
        </NeutralContainer>
      </div>
    </HelpSection>
  </div>
</template>
