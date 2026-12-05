/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import type {
  AttendanceTemplate,
  AttendanceTemplateField,
  EventFieldEntry,
  MemberGroup,
  UserTag,
} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import EventFieldList from '../EventFieldList.vue'

/**
 * The attendance template an appointment's sheet is taken with, and the appointment's fields, such as its
 * place and meeting point. The appointment form and the creation wizard both mount these fields.
 */
const templateId = defineModel<string>('templateId', {required: true})
const fields = defineModel<EventFieldEntry[]>('fields', {required: true})

defineProps<{
  templates: AttendanceTemplate[]
  /** Whether the template is chosen here, which a part of an event group leaves to its group. */
  showsTemplate: boolean
  attendanceFields?: AttendanceTemplateField[]
  showValue?: boolean
  allMembers?: MemberLike[]
  groups?: MemberGroup[]
  groupMembers?: Map<number, MemberLike[]>
  tags?: UserTag[]
  tagMembers?: Map<number, MemberLike[]>
  recurring: boolean
}>()

const {t} = useI18n()
</script>

<template>
  <div v-if="showsTemplate" class="space-y-1">
    <FieldLabel>{{ t('events.template') }}</FieldLabel>
    <SelectInput v-model="templateId" class="w-full" data-testid="event-attendance-template">
      <option value="">-</option>
      <option v-for="tpl in templates" :key="tpl.id" :value="String(tpl.id)">{{ tpl.name }}</option>
    </SelectInput>
  </div>

  <EventFieldList
      v-model:fields="fields"
      compact
      :attendance-fields="attendanceFields"
      :show-value="showValue"
      :all-members="allMembers"
      :groups="groups"
      :group-members="groupMembers"
      :tags="tags"
      :tag-members="tagMembers"
      :recurring="recurring"
  />
</template>
