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

/** The appointment wizard step by step. Stations and associations both read this article. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.eventWizard.title')" :subtitle="t('helpCenter.eventWizard.subtitle')">
    <HelpPermissionGuard :permissions="[StationPermission.EVENT_EDIT]" :label="t('helpCenter.permissionLabel.eventEdit')">
      {{ t('helpCenter.eventWizard.permissionText') }}
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.eventWizard.whatIs')">
      <p>{{ t('helpCenter.eventWizard.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventWizard.templateTitle')">
      <p>{{ t('helpCenter.eventWizard.templateText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventWizard.stepsTitle')">
      <p>{{ t('helpCenter.eventWizard.stepsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventWizard.createTitle')">
      <p>{{ t('helpCenter.eventWizard.createText') }}</p>
      <p>{{ t('helpCenter.eventWizard.draftText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.eventWizard.tip') }}</HelpTip>
  </HelpArticle>
</template>
