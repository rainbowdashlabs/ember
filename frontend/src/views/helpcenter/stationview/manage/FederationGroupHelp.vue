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
import PairStateBadge from '@/components/federationgroup/PairStateBadge.vue'
import {FederationGroupNotPairedReason, FederationGroupPairState, StationPermission} from '@/api/generated/schema'

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.federationGroup.title')" :subtitle="t('helpCenter.federationGroup.subtitle')">
    <HelpSection :title="t('helpCenter.federationGroup.whatIs')">
      <p>{{ t('helpCenter.federationGroup.whatIsText') }}</p>
    </HelpSection>
    <NeutralContainer class="flex flex-wrap gap-2">
      <PairStateBadge :pair="FederationGroupPairState.PAIRED" :reason="null"/>
      <PairStateBadge :pair="FederationGroupPairState.PAUSED" :reason="null"/>
      <PairStateBadge :pair="FederationGroupPairState.NOT_PAIRED" :reason="FederationGroupNotPairedReason.EXCLUDED"/>
    </NeutralContainer>
    <HelpSection :title="t('helpCenter.federationGroup.membersTitle')">
      <p>{{ t('helpCenter.federationGroup.membersText') }}</p>
    </HelpSection>
    <HelpPermissionGuard :permissions="[StationPermission.STATION_FEDERATION]" :label="t('helpCenter.federationGroup.managersTitle')">
      <HelpSection :title="t('helpCenter.federationGroup.managersTitle')">
        <p>{{ t('helpCenter.federationGroup.managersText') }}</p>
      </HelpSection>
    </HelpPermissionGuard>
    <HelpTip>{{ t('helpCenter.federationGroup.tip') }}</HelpTip>
  </HelpArticle>
</template>
