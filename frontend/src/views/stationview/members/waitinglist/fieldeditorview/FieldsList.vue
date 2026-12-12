/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import QuestionListEditor from '@/components/input/questionsettings/QuestionListEditor.vue'
import FieldEditor from './FieldEditor.vue'
import {blankDraft, type WaitingListFieldDraft} from './waitingListFieldDraft'

/**
 * The fields of a waiting list, each edited where it stands, as the questions of an appointment are.
 *
 * <p>They were a list of names with a dialog behind each and a pair of arrows that wrote every move
 * at once. Now the list is the editor: a field is written in its row and dragged to another place,
 * and the whole list is saved at once.
 */
const fields = defineModel<WaitingListFieldDraft[]>('fields', {required: true})

const props = defineProps<{
  listName: string
  /** Writes every field as it stands; the button shows saving and saved. */
  saveFields: () => Promise<void>
}>()

const emit = defineEmits<{
  delete: [index: number]
}>()

const {t} = useI18n()
</script>

<template>
  <QuestionListEditor v-model="fields" :title="`${t('waitingList.fields')} - ${listName}`" :hint="t('waitingList.fieldsHint')"
                      :empty-text="t('waitingList.noFields')" :add-label="t('waitingList.addField')"
                      :save-label="t('waitingList.saveFields')" :create="blankDraft" :save-fields="props.saveFields"
                      row-test-id="waiting-list-field-row" data-testid="waiting-list-fields" @delete="emit('delete', $event)">
    <template #row="{field, update, remove}">
      <FieldEditor :model-value="field" @update:model-value="update" @remove="remove"/>
    </template>
  </QuestionListEditor>
</template>
