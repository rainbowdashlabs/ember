/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import QuestionValueInput from '@/components/input/QuestionValueInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import FileInput from '@/components/input/FileInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import type {LaidOutField} from '@/components/profilefields/ProfileFieldsLayout.vue'
import {fieldSuggestions} from '@/api'
import {parseFieldConfig} from '@/api/profileFields'
import type {FieldSuggestionView} from '@/api/generated/schema'
import {questionKindOf} from '@/util/questions'
import {describeFailure, type Failure} from '@/util/failure'
import {decodedAnswer} from './suggestedAnswer'

/**
 * Suggests a new answer to a read-only question: the answer, a note for the people deciding and, where
 * the question asks for one, the document that shows it, with the station's hint on which document is
 * meant. A suggestion that waits already is changed rather than added to.
 */
const show = defineModel<boolean>({required: true})

const props = defineProps<{
  memberId: number
  field: LaidOutField
  open?: FieldSuggestionView
}>()

const emit = defineEmits<{
  sent: []
}>()

const {t} = useI18n()

const settings = computed(() => parseFieldConfig(props.field.config))
const documentRequired = computed(() => !!settings.value.suggestionDocumentRequired)

const value = ref(props.open ? decodedAnswer(props.open.value) : '')
const note = ref(props.open?.note ?? '')
const file = ref<File | null>(null)
const sending = ref(false)
const failure = ref<Failure | null>(null)

const missingDocument = computed(() => documentRequired.value && !file.value)

async function submit() {
  if (missingDocument.value) return
  sending.value = true
  failure.value = null
  try {
    await fieldSuggestions.suggest(props.memberId, props.field.id, {
      value: JSON.stringify(value.value),
      note: note.value,
      file: file.value,
    })
    emit('sent')
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <Modal v-model="show">
    <form class="space-y-4" data-testid="suggest-field-modal" @submit.prevent="submit">
      <SectionHeader>{{ t('fieldSuggestions.title', {field: field.name}) }}</SectionHeader>
      <MutedText tag="p" size="sm">{{ t('fieldSuggestions.explanation') }}</MutedText>

      <div class="space-y-1">
        <FieldLabel>{{ t('fieldSuggestions.newAnswer') }}</FieldLabel>
        <QuestionValueInput v-model="value" :kind="questionKindOf(field.fieldType) ?? 'TEXT'"
                            :options="settings.options ?? []" data-testid="suggest-field-value"/>
      </div>

      <div class="space-y-1">
        <FieldLabel>{{ t('fieldSuggestions.note') }}</FieldLabel>
        <TextAreaInput v-model="note" :rows="2" :maxlength="500" :placeholder="t('fieldSuggestions.notePlaceholder')"
                       data-testid="suggest-field-note"/>
      </div>

      <div class="space-y-1">
        <FieldLabel>
          {{ t('fieldSuggestions.document') }}
          <span v-if="documentRequired" class="text-error">*</span>
        </FieldLabel>
        <MutedText v-if="documentRequired && settings.suggestionDocumentHint" tag="p" size="sm"
                   data-testid="suggest-field-hint">
          {{ settings.suggestionDocumentHint }}
        </MutedText>
        <MutedText v-if="open?.fileName" tag="p" size="sm">
          {{ t('fieldSuggestions.replacesDocument', {name: open.fileName}) }}
        </MutedText>
        <FileInput data-testid="suggest-field-file" @select="file = $event"/>
      </div>

      <FailureAlert :failure="failure"/>

      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton type="submit" :disabled="sending || missingDocument" data-testid="suggest-field-send">
          {{ t('fieldSuggestions.send') }}
        </PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>
</template>
