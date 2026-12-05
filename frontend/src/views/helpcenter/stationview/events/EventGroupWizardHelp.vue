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
import {StationPermission} from '@/api/generated/schema'

/** The event group wizard step by step, with what blocks make of the appointments. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.eventGroupWizard.title')" :subtitle="t('helpCenter.eventGroupWizard.subtitle')">
    <HelpPermissionGuard :permissions="[StationPermission.EVENT_EDIT]" :label="t('helpCenter.permissionLabel.eventEdit')">
      {{ t('helpCenter.eventGroupWizard.permissionText') }}
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.eventGroupWizard.whatIs')">
      <p>{{ t('helpCenter.eventGroupWizard.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventGroupWizard.blocksTitle')">
      <p>{{ t('helpCenter.eventGroupWizard.blocksText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventGroupWizard.stepsTitle')">
      <p>{{ t('helpCenter.eventGroupWizard.stepsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventGroupWizard.createTitle')">
      <p>{{ t('helpCenter.eventGroupWizard.createText') }}</p>
      <p>{{ t('helpCenter.eventGroupWizard.draftText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.eventGroupWizard.tip') }}</HelpTip>
  </HelpArticle>
</template>
