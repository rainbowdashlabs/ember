/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import EventNewHelp from '~/views/helpcenter/stationview/events/EventNewHelp.vue'

definePageMeta({
  layout: 'helpcenter-cluster',
  name: 'help-cluster-event-new',
})
</script>

<template>
  <EventNewHelp wizard-help="help-cluster-event-wizard"/>
</template>
