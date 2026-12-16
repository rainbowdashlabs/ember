/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import ProfileFieldsLayout, {type LaidOutField} from '@/components/profilefields/ProfileFieldsLayout.vue'
import {fieldSuggestions} from '@/api'
import type {FieldSuggestionView} from '@/api/generated/schema'
import SuggestionDecisionMarker from './SuggestionDecisionMarker.vue'

/**
 * A member's form as somebody who keeps their answers sees it, with the answers suggested for it under the
 * questions they belong to, where the reader may decide them.
 */
const props = defineProps<{
  memberId: number
  fields: LaidOutField[]
  getValue: (field: LaidOutField) => string
  canEditReadonly?: boolean
  /** Called once a suggestion was approved or denied, with whether the answer took it. */
  onDecided?: (suggestion: FieldSuggestionView, approved: boolean) => void
}>()

const emit = defineEmits<{
  update: [field: LaidOutField, value: string]
}>()

const decidable = ref<FieldSuggestionView[]>([])

async function load() {
  const member = props.memberId
  try {
    const open = await fieldSuggestions.listOpenOf(member)
    if (member === props.memberId) decidable.value = open.filter(suggestion => suggestion.decidable)
  } catch {
    decidable.value = []
  }
}

function suggestionFor(field: LaidOutField): FieldSuggestionView | undefined {
  if ((field.origin ?? 'STATION') !== 'STATION') return undefined
  return decidable.value.find(suggestion => suggestion.fieldId === field.id)
}

function decided(suggestion: FieldSuggestionView, approved: boolean) {
  void load()
  props.onDecided?.(suggestion, approved)
}

watch(() => props.memberId, () => void load(), {immediate: true})
</script>

<template>
  <ProfileFieldsLayout :fields="fields" :get-value="getValue" :can-edit-readonly="canEditReadonly"
                       @update="(field, value) => emit('update', field, value)">
    <template #field-extra="{field}">
      <SuggestionDecisionMarker v-if="suggestionFor(field)" :suggestion="suggestionFor(field)!"
                                :on-decided="decided"/>
    </template>
  </ProfileFieldsLayout>
</template>
