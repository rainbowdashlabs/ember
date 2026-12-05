/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import {StationPermission} from '@/api/generated/schema'
import FieldsList from '@/views/stationview/manage/attendanceconfigedit/FieldsList.vue'
import type {AttendanceFieldDraft} from '@/views/stationview/manage/attendanceconfigedit/attendanceFieldDraft'

/** The attendance template wizard step by step, with its fields step drawn with the editor's field list. */
const {t} = useI18n()

const fields = ref<AttendanceFieldDraft[]>([])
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
      <div class="mt-3">
        <FieldsList v-model:fields="fields" :available-groups="[]" offer-presets
                    @delete="index => (fields = fields.filter((_, i) => i !== index))"/>
      </div>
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
