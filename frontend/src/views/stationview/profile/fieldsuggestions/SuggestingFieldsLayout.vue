/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {watch} from 'vue'
import ProfileFieldsLayout, {type LaidOutField} from '@/components/profilefields/ProfileFieldsLayout.vue'
import {useFieldSuggestions} from '@/composables/useFieldSuggestions'
import FieldSuggestionControl from './FieldSuggestionControl.vue'

/**
 * A member's form as the member or a guardian fills it in, with what can be suggested under each
 * read-only question: the suggestion that waits, or the offer to make one.
 */
const props = defineProps<{
  memberId: number
  fields: LaidOutField[]
  getValue: (field: LaidOutField) => string
}>()

const emit = defineEmits<{
  update: [field: LaidOutField, value: string]
}>()

const suggestions = useFieldSuggestions()

watch(() => props.memberId, member => {
  void suggestions.load(member).catch(() => undefined)
}, {immediate: true})

function reload() {
  void suggestions.reload().catch(() => undefined)
}
</script>

<template>
  <ProfileFieldsLayout :fields="fields" :get-value="getValue" @update="(field, value) => emit('update', field, value)">
    <template #field-extra="{field}">
      <FieldSuggestionControl
          :member-id="memberId"
          :field="field"
          :suggestable="suggestions.takesSuggestion(field.id, field.origin)"
          :open="suggestions.openFor(field.id, field.origin)"
          :on-changed="reload"/>
    </template>
  </ProfileFieldsLayout>
</template>
