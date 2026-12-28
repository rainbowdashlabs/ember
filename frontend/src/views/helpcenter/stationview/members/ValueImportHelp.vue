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
import RowStateBadge from '@/views/stationview/members/importshared/previewstep/RowStateBadge.vue'

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.membersImportValues.title')" :subtitle="t('helpCenter.membersImportValues.subtitle')">
    <HelpSection :title="t('helpCenter.membersImportValues.whatIs')">
      <p>{{ t('helpCenter.membersImportValues.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersImportValues.whoTitle')">
      <p>{{ t('helpCenter.membersImportValues.whoText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersImportValues.matchTitle')">
      <p>{{ t('helpCenter.membersImportValues.matchText') }}</p>
      <div class="flex gap-2 flex-wrap">
        <RowStateBadge state="PRESENT"/>
        <RowStateBadge state="POSSIBLE"/>
        <RowStateBadge state="NEW"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersImportValues.previewTitle')">
      <p>{{ t('helpCenter.membersImportValues.previewText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.membersImportValues.tip') }}</HelpTip>
  </HelpArticle>
</template>
