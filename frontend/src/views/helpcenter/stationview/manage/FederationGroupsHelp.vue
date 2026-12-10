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
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import GroupSettingsForm from '@/components/federationgroup/GroupSettingsForm.vue'
import GroupCard from '@/views/stationview/manage/federationgroupsview/GroupCard.vue'
import WaitingJoins from '@/views/stationview/manage/federationgroupsview/WaitingJoins.vue'
import {otherGroup, sampleGroup, sampleWaiting} from '../federationGroupSamples'
import {DiscoveryVisibility, GroupJoinPolicy, GroupRole, StationPermission} from '@/api/generated/schema'

const {t} = useI18n()

const managed = {...sampleGroup(t, GroupRole.MANAGER), handover: {stationName: t('helpCenter.sample.stations.north'), since: '2026-11-20T10:00:00Z'}}
const member = otherGroup(t)
const waiting = sampleWaiting(t)
const draft = {
  name: t('helpCenter.federationGroups.sample.groupName'),
  description: t('helpCenter.federationGroups.sample.groupDescription'),
  joinPolicy: GroupJoinPolicy.REQUEST,
  discoveryVisibility: DiscoveryVisibility.INSTANCE,
  intendedCapabilities: managed.intendedCapabilities,
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.federationGroups.title')" :subtitle="t('helpCenter.federationGroups.subtitle')">
    <HelpSection :title="t('helpCenter.federationGroups.whatIs')">
      <p>{{ t('helpCenter.federationGroups.whatIsText') }}</p>
      <p>{{ t('helpCenter.federationGroups.whatIsText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroups.listTitle')">
      <p>{{ t('helpCenter.federationGroups.listText') }}</p>
      <p>{{ t('helpCenter.federationGroups.listText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroups.exampleTitle')">
      <p>{{ t('helpCenter.federationGroups.exampleText') }}</p>
      <NeutralContainer class="space-y-4">
        <ButtonRow align="end">
          <SecondaryButton :icon="['fas', 'right-to-bracket']" disabled>{{ t('federationGroups.join') }}</SecondaryButton>
          <PrimaryButton :icon="['fas', 'plus']" disabled>{{ t('federationGroups.create') }}</PrimaryButton>
        </ButtonRow>
        <ul class="space-y-2">
          <li><GroupCard :group="managed"/></li>
          <li><GroupCard :group="member"/></li>
        </ul>
        <WaitingJoins :waiting="waiting"/>
      </NeutralContainer>
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.STATION_FEDERATION]" :label="t('helpCenter.federationGroups.createTitle')">
      <HelpSection :title="t('helpCenter.federationGroups.createTitle')">
        <p>{{ t('helpCenter.federationGroups.createText') }}</p>
        <p>{{ t('helpCenter.federationGroups.createText2') }}</p>
      </HelpSection>

      <HelpSection :title="t('helpCenter.federationGroups.createExampleTitle')">
        <NeutralContainer>
          <GroupSettingsForm :model-value="draft"/>
        </NeutralContainer>
      </HelpSection>

      <HelpSection :title="t('helpCenter.federationGroups.joinTitle')">
        <p>{{ t('helpCenter.federationGroups.joinText') }}</p>
        <p>{{ t('helpCenter.federationGroups.joinText2') }}</p>
      </HelpSection>

      <HelpSection :title="t('helpCenter.federationGroups.joinExampleTitle')">
        <NeutralContainer class="space-y-4">
          <MutedText tag="p" size="sm">{{ t('federationGroups.joinHint') }}</MutedText>
          <LabelledField :label="t('federationGroups.code')">
            <TextInput :model-value="managed.groupCode" class="font-mono text-sm" disabled/>
          </LabelledField>
          <LabelledField :label="t('federationGroups.message')" :help="t('federationGroups.messageHint')" hint>
            <TextAreaInput :model-value="t('helpCenter.federationGroups.sample.message')" :rows="3" disabled/>
          </LabelledField>
          <ButtonRow pair align="end">
            <SecondaryButton disabled>{{ t('common.cancel') }}</SecondaryButton>
            <PrimaryButton disabled>{{ t('federationGroups.join') }}</PrimaryButton>
          </ButtonRow>
        </NeutralContainer>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.federationGroups.pairsTitle')">
      <p>{{ t('helpCenter.federationGroups.pairsText') }}</p>
      <p>{{ t('helpCenter.federationGroups.pairsText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federationGroups.moveTitle')">
      <p>{{ t('helpCenter.federationGroups.moveText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.federationGroups.tip') }}</HelpTip>
  </HelpArticle>
</template>
