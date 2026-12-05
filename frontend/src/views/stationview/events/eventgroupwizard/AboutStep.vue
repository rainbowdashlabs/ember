/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {EventGroupEditor} from '../eventgroupeditview/useEventGroupEditor'
import EventGroupAboutSection from '../eventgroupeditview/EventGroupAboutSection.vue'

/** The name, description, color, fields and date settings of the new event group, with the editor's own section. */
const props = defineProps<{
  editor: EventGroupEditor
}>()

const details = props.editor.details
const fields = props.editor.fields
</script>

<template>
  <EventGroupAboutSection
      v-model:details="details" v-model:fields="fields" :event-group-id="null" :settings="editor.dateSettings"
      :members="editor.members.value" :groups="editor.groups.value" :group-members="editor.groupMembers.value" :tags="editor.tags.value"
  />
</template>
