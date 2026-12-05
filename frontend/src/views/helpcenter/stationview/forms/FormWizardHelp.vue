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

/** The form wizard step by step, from the purpose to the summary. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.formWizard.title')" :subtitle="t('helpCenter.formWizard.subtitle')">
    <HelpPermissionGuard :permissions="[StationPermission.POLL_CREATE]" :label="t('helpCenter.permissionLabel.pollCreate')">
      {{ t('helpCenter.formWizard.permissionText') }}
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.formWizard.whatIs')">
      <p>{{ t('helpCenter.formWizard.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.formWizard.purposeTitle')">
      <p>{{ t('helpCenter.formWizard.purposeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.formWizard.questionsTitle')">
      <p>{{ t('helpCenter.formWizard.questionsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.formWizard.createTitle')">
      <p>{{ t('helpCenter.formWizard.createText') }}</p>
      <p>{{ t('helpCenter.formWizard.draftText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.formWizard.tip') }}</HelpTip>
  </HelpArticle>
</template>
