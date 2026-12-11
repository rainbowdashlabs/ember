/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import BuilderHelp from '~/views/helpcenter/stationview/forms/BuilderHelp.vue'

definePageMeta({
  layout: 'helpcenter',
  name: 'help-forms-create',
})
</script>

<template>
  <BuilderHelp wizard-help="help-forms-wizard"/>
</template>
