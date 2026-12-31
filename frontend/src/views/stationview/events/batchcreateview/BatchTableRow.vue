/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import EventFieldValueInput from '../eventshared/EventFieldValueInput.vue'
import {FieldType, type BatchRow, type EventFieldEntry, type MemberWithName} from '@/api/generated/schema'
import {formatDate, formatTime} from '@/util/format'

/** One appointment of a batch: its date, the controls handed in beside it, its name and its answers. */
defineProps<{
  fields: (EventFieldEntry & {name: string})[]
  allMembers: MemberWithName[]
  groupMembers: Map<number, MemberWithName[]>
  tagMembers: Map<number, MemberWithName[]>
}>()

const row = defineModel<BatchRow>('row', {required: true})

defineEmits<{
  remove: []
}>()

const {t} = useI18n()

function setAnswer(fieldName: string, value: string) {
  row.value = {...row.value, fieldValues: {...(row.value.fieldValues ?? {}), [fieldName]: value}}
}
</script>

<template>
  <tr class="border-b border-(--border)" data-testid="batch-row">
    <td class="p-2 whitespace-nowrap">
      {{ formatDate(row.startTime) }}
      <MutedText tag="span" size="sm">{{ formatTime(row.startTime) }} - {{ formatTime(row.endTime) }}</MutedText>
    </td>
    <td class="p-2">
      <slot/>
    </td>
    <td class="p-2">
      <TextInput :model-value="row.name ?? ''" class="min-w-40"
                 @update:model-value="row = {...row, name: $event ?? null}"/>
    </td>
    <td v-for="field in fields" :key="field.name" class="p-2">
      <EventFieldValueInput
          :field-type="field.fieldType ?? FieldType.TEXT"
          :config="field.config"
          :all-members="allMembers"
          :group-members="groupMembers"
          :tag-members="tagMembers"
          :model-value="row.fieldValues?.[field.name] ?? ''"
          @update:model-value="setAnswer(field.name, $event)"
      />
    </td>
    <td class="p-2">
      <DeleteButton :label="t('batchCreate.removeRow')" @click="$emit('remove')"/>
    </td>
  </tr>
</template>
