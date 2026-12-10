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
import GroupRoleBadge from '@/components/federationgroup/GroupRoleBadge.vue'
import GroupLogo from '@/components/federationgroup/GroupLogo.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import {GroupRole} from '@/api/generated/schema'

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.federationGroups.title')" :subtitle="t('helpCenter.federationGroups.subtitle')">
    <HelpSection :title="t('helpCenter.federationGroups.whatIs')">
      <p>{{ t('helpCenter.federationGroups.whatIsText') }}</p>
    </HelpSection>
    <NeutralContainer class="flex items-center gap-3">
      <GroupLogo :url="null" :name="t('helpCenter.federationGroups.title')"/>
      <span class="flex-1 font-medium">{{ t('helpCenter.federationGroups.title') }}</span>
      <GroupRoleBadge :role="GroupRole.MANAGER"/>
    </NeutralContainer>
    <HelpSection :title="t('helpCenter.federationGroups.howTo')">
      <p>{{ t('helpCenter.federationGroups.howToText') }}</p>
    </HelpSection>
    <HelpTip>{{ t('helpCenter.federationGroups.tip') }}</HelpTip>
  </HelpArticle>
</template>
