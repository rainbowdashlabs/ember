/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'
import ViaGroupBadges from '@/components/federationgroup/ViaGroupBadges.vue'
import {SAMPLE_GROUP_UID, SAMPLE_OTHER_GROUP_UID, sampleShareGroups} from '../federationGroupSamples'

/**
 * The group badges and the group filter of a list of what partners share, for every help page of such a list: the
 * filter with one group chosen and the badges of an item that came through both sample groups.
 */
const {t} = useI18n()
const shareGroups = sampleShareGroups(t)
</script>

<template>
  <HelpSection :title="t('helpCenter.federationGroupShare.badgeTitle')">
    <p>{{ t('helpCenter.federationGroupShare.badgeText') }}</p>
    <p>{{ t('helpCenter.federationGroupShare.filterText') }}</p>
    <NeutralContainer class="space-y-3">
      <GroupFilterChips :model-value="SAMPLE_GROUP_UID" :groups="shareGroups"/>
      <ViaGroupBadges :via-groups="[SAMPLE_GROUP_UID, SAMPLE_OTHER_GROUP_UID]" :groups="shareGroups"/>
    </NeutralContainer>
    <HelpTip>{{ t('helpCenter.federationGroupShare.badgeTip') }}</HelpTip>
  </HelpSection>
</template>
