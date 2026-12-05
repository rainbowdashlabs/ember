/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FieldDraftEditor from './FieldDraftEditor.vue'
import FieldRow from './FieldRow.vue'
import {draftFieldComplete, FIELD_PRESETS, newFieldDraft, presetFieldDraft, type FieldPreset, type FieldScope} from './drafts'
import type {DraftField} from './types'

/**
 * Fields written down before the thing they belong to exists, kept as drafts until it is created.
 *
 * <p>The same editor and rows as the fields panel, so a field is written the same way before and after
 * the inventory exists; only saving differs, because there is nothing to save onto yet. A few common
 * fields can be added with one click. A key used twice is held back, since creating would refuse it.
 */
const fields = defineModel<DraftField[]>({required: true})

const props = withDefaults(defineProps<{
  scope?: FieldScope
}>(), {scope: () => ({artId: null, itemId: null})})

const {t} = useI18n()

const draft = ref<DraftField | null>(null)
const editingIndex = ref<number | null>(null)

const others = computed(() => fields.value.filter((_, index) => index !== editingIndex.value))
const canKeep = computed(() => draft.value !== null && draftFieldComplete(draft.value, others.value))
const presets = computed(() => FIELD_PRESETS.filter(preset =>
  !fields.value.some(field => field.label === t(preset.labelKey))))

function nextSortOrder() {
  return fields.value.length * 10
}

function startNew() {
  draft.value = newFieldDraft(props.scope, nextSortOrder())
  editingIndex.value = null
}

function startEdit(index: number) {
  const field = fields.value[index]
  if (!field) return
  draft.value = {...field}
  editingIndex.value = index
}

function addPreset(preset: FieldPreset) {
  fields.value = [...fields.value, presetFieldDraft(props.scope, nextSortOrder(), t(preset.labelKey), preset.fieldType)]
}

function cancel() {
  draft.value = null
  editingIndex.value = null
}

function keep() {
  const kept = draft.value
  if (!kept || !canKeep.value) return
  const index = editingIndex.value
  fields.value = index === null
    ? [...fields.value, kept]
    : fields.value.map((field, i) => (i === index ? kept : field))
  cancel()
}

function remove(index: number) {
  fields.value = fields.value
    .filter((_, i) => i !== index)
    .map((field, i) => ({...field, sortOrder: i * 10}))
}
</script>

<template>
  <div class="space-y-3" data-testid="draft-fields">
    <MutedText v-if="fields.length === 0" tag="p" size="sm">{{ t('inventory.createWizard.fields.none') }}</MutedText>
    <div v-else>
      <FieldRow
          v-for="(field, index) in fields"
          :key="`${field.key}-${index}`"
          :field="field"
          @delete="remove(index)"
          @edit="startEdit(index)"
      />
    </div>

    <FieldDraftEditor v-if="draft" v-model:draft="draft" :submitting="false" :can-save="canKeep" @cancel="cancel" @save="keep"/>
    <ButtonRow v-else>
      <SecondaryButton :icon="['fas', 'plus']" data-testid="draft-field-add" @click="startNew">
        {{ t('inventory.fields.add') }}
      </SecondaryButton>
      <SecondaryButton
          v-for="preset in presets"
          :key="preset.labelKey"
          :data-testid="`draft-field-preset-${preset.fieldType}`"
          @click="addPreset(preset)"
      >
        {{ t(preset.labelKey) }}
      </SecondaryButton>
    </ButtonRow>
  </div>
</template>
