/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {isRecurringEvent} from '@/api/events'
import type {EventEditor} from '../eventeditview/useEventEditor'
import EventSheetFields from '../eventshared/form/EventSheetFields.vue'
import FieldDefaultsCard from '../eventeditview/FieldDefaultsCard.vue'

/**
 * The attendance template, the appointment's fields with their values and the starting values of the
 * sheet's fields, with the appointment form's own fields and the editor's own starting value card.
 */
const props = defineProps<{
  editor: EventEditor
}>()

const state = props.editor.form.state
const data = computed(() => props.editor.data.props.value)
</script>

<template>
  <EventSheetFields
      v-model:fields="state.fields"
      v-model:template-id="state.templateId"
      :all-members="data.allMembers"
      :attendance-fields="data.attendanceFields"
      :group-members="data.groupMembers"
      :groups="data.groups"
      :recurring="isRecurringEvent(state.eventType)"
      shows-template
      :tags="data.tags"
      :templates="data.templates"
      show-value
  />
  <FieldDefaultsCard
      v-if="data.currentTemplateFields.length > 0"
      :defaults="props.editor.fieldDefaults.defaults.value"
      :fields="data.currentTemplateFields"
      @update:source="props.editor.fieldDefaults.setSource"
      @update:value="props.editor.fieldDefaults.setValue"
  />
</template>
