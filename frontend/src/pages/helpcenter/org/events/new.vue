/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import EventNewHelp from '~/views/helpcenter/stationview/events/EventNewHelp.vue'

definePageMeta({
  layout: 'helpcenter',
  name: 'help-event-new',
})
</script>

<template>
  <EventNewHelp wizard-help="help-event-wizard"/>
</template>
