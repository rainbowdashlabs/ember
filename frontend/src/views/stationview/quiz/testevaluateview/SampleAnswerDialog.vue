/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import { quiz } from '@/api'
import { useAsyncAction } from '@/composables/useAsyncAction'

/**
 * Adds a member's answer the AI found right to the question's sample answers. The text can be corrected first, for
 * a spelling mistake; the member's answer itself stays as it was given.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  questionId: number
  answer: string
}>()

const emit = defineEmits<{
  added: []
}>()

const { t } = useI18n()

const text = ref('')

const { running, failure, clearError, run } = useAsyncAction(async () => {
  if (!text.value.trim()) return false
  await quiz.addSampleAnswer(props.questionId, text.value.trim())
  emit('added')
  show.value = false
  return true
})

watch(show, open => {
  if (!open) return
  clearError()
  text.value = props.answer
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.aiGrade.sampleTitle') }}</SubHeader>
      <FieldHint>{{ t('quiz.aiGrade.sampleHint') }}</FieldHint>
      <TextInput v-model="text" :aria-label="t('quiz.aiGrade.sampleTitle')" data-testid="sample-answer-text" />
      <FailureAlert :failure="failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'check']" :disabled="running || !text.trim()" data-testid="sample-answer-save" @click="run">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
