/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import EventEditHelp from './EventEditHelp.vue'

/** The article on creating an appointment, with the tip to the wizard of the panel it is read in. */
defineProps<{
  /** The help page of the appointment wizard in this panel. */
  wizardHelp: string
}>()
</script>

<template>
  <EventEditHelp :wizard-help="wizardHelp"/>
</template>
