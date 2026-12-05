/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {EventEditor} from '../eventeditview/useEventEditor'
import EventNameField from '../eventshared/form/EventNameField.vue'
import EventScheduleFields from '../eventshared/form/EventScheduleFields.vue'
import EventCategoryField from '../eventshared/form/EventCategoryField.vue'
import EventDescriptionField from '../eventshared/form/EventDescriptionField.vue'

/** What the appointment is and when it takes place, with the appointment form's own fields. */
const props = defineProps<{
  editor: EventEditor
}>()

const state = props.editor.form.state
const data = props.editor.data
</script>

<template>
  <div class="space-y-4">
    <EventNameField v-model="state.name"/>
    <EventScheduleFields
        v-model:day-of-week="state.dayOfWeek"
        v-model:end-time="state.endTime"
        v-model:event-type="state.eventType"
        v-model:repeat-count="state.repeatCount"
        v-model:repeat-until="state.repeatUntil"
        v-model:start-time="state.startTime"
    />
    <EventCategoryField v-model="state.categoryId" :categories="data.props.value.categories"/>
    <EventDescriptionField v-model="state.description"/>
  </div>
</template>
