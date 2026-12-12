/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import QuestionCard from '@/components/input/questionsettings/QuestionCard.vue'
import QuestionListEditor from '@/components/input/questionsettings/QuestionListEditor.vue'
import {OfferedFieldTypes} from '@/api/fieldTypes'
import {blankRentalField, type RentalFieldDraft} from './rentalFieldDraft'

/**
 * The questions every guest answers with a request, beside name, mail and phone, which are always asked. They are
 * edited as the waiting list's questions are: added, changed and moved here, written with one save.
 */
const fields = defineModel<RentalFieldDraft[]>({required: true})

const props = defineProps<{
  /** Writes every question as it stands and their order. */
  saveFields: () => Promise<void>
}>()

const emit = defineEmits<{
  delete: [index: number]
}>()

const {t} = useI18n()
</script>

<template>
  <QuestionListEditor v-model="fields" :title="t('lendingRental.questionsTitle')" :hint="t('lendingRental.questionsHint')"
                      :empty-text="t('lendingRental.questionsEmpty')" :add-label="t('lendingRental.questionAdd')"
                      :save-label="t('lendingRental.questionsSave')" :create="blankRentalField" :save-fields="props.saveFields"
                      row-test-id="rental-question" data-testid="rental-questions" @delete="emit('delete', $event)">
    <template #row="{field, update, remove}">
      <QuestionCard
          :field-type="field.fieldType"
          :name="field.name"
          :name-label="t('lendingRental.questionName')"
          :name-placeholder="t('lendingRental.questionNamePlaceholder')"
          :offers="['options', 'required']"
          :settings="field.settings"
          :types="OfferedFieldTypes.RENTAL"
          @remove="remove"
          @update:field-type="fieldType => update({...field, fieldType})"
          @update:name="name => update({...field, name})"
          @update:settings="settings => update({...field, settings})"
      />
    </template>
  </QuestionListEditor>
</template>
