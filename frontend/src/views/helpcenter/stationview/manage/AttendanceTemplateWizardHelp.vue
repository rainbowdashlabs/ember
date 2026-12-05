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

/** The attendance template wizard step by step, from the name to the summary. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.attendanceTemplateWizard.title')" :subtitle="t('helpCenter.attendanceTemplateWizard.subtitle')">
    <HelpPermissionGuard :permissions="[StationPermission.ATTENDANCE_CONFIGURE]" :label="t('helpCenter.permissionLabel.attendanceConfigure')">
      {{ t('helpCenter.attendanceTemplateWizard.permissionText') }}
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.attendanceTemplateWizard.whatIs')">
      <p>{{ t('helpCenter.attendanceTemplateWizard.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceTemplateWizard.whoTitle')">
      <p>{{ t('helpCenter.attendanceTemplateWizard.whoText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceTemplateWizard.fieldsTitle')">
      <p>{{ t('helpCenter.attendanceTemplateWizard.fieldsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceTemplateWizard.timeTitle')">
      <p>{{ t('helpCenter.attendanceTemplateWizard.timeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceTemplateWizard.createTitle')">
      <p>{{ t('helpCenter.attendanceTemplateWizard.createText') }}</p>
      <p>{{ t('helpCenter.attendanceTemplateWizard.draftText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.attendanceTemplateWizard.tip') }}</HelpTip>
  </HelpArticle>
</template>
