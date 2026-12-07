/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import AttendanceTemplateWizardView from '~/views/stationview/manage/AttendanceTemplateWizardView.vue'

definePageMeta({
  layout: 'station',
  name: 'station-attendance-config-wizard',
})
</script>

<template>
  <AttendanceTemplateWizardView />
</template>
