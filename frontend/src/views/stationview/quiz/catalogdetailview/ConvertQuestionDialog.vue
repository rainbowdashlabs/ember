/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {ai} from '@/api'
import type {ConvertedQuestion, QuizQuestion, QuizQuestionType} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {ensureAiCredentials} from '@/util/aiCredentials'
import {FailureKind, type Failure} from '@/util/failure'
import Alert from '@/components/feedback/Alert.vue'
import {convertTargetsFor, PICTURE_TYPES} from './convertTargets'

/**
 * Asks which type a question is to become and has the AI rewrite it. The rewritten question is handed on
 * unsaved, so it opens in the editor for a person to check and save. A rewrite that arrives after the dialog was
 * closed is dropped, so it cannot replace a question somebody has opened since.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  question: QuizQuestion | null
}>()

const emit = defineEmits<{
  proposed: [question: QuizQuestion, proposal: ConvertedQuestion]
}>()

const {t} = useI18n()

const targets = computed(() => convertTargetsFor(props.question?.quizQuestionType))
const showsPictures = computed(() => !!props.question && PICTURE_TYPES.has(props.question.quizQuestionType))
const target = ref<QuizQuestionType | ''>('')

const noKey = ref<Failure | null>(null)

const {running, failure, clearError, run} = useAsyncAction(async () => {
  const question = props.question
  if (!question || !target.value) return false
  const credentials = await ensureAiCredentials()
  if (!credentials.available) {
    noKey.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return false
  }
  const proposal = await ai.convertQuestion({
    questionId: question.id,
    targetType: target.value,
    provider: credentials.provider,
    model: credentials.model || null,
  })
  if (!show.value || props.question?.id !== question.id) return false
  emit('proposed', question, proposal)
  show.value = false
  return true
})

watch(show, open => {
  if (!open) return
  clearError()
  noKey.value = null
  target.value = targets.value[0] ?? ''
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.convert.title') }}</SubHeader>
      <p v-if="question" class="text-sm">{{ question.title }}</p>
      <div>
        <FieldLabel hint class="mb-1">{{ t('quiz.convert.target') }}</FieldLabel>
        <SelectInput v-model="target" class="w-full" data-testid="convert-target">
          <option v-for="type in targets" :key="type" :value="type">{{ t(`quiz.questionTypes.${type}`) }}</option>
        </SelectInput>
        <FieldHint class="mt-1">{{ t('quiz.convert.reviewHint') }}</FieldHint>
      </div>
      <Alert v-if="showsPictures" variant="info" data-testid="convert-picture-hint">{{ t('quiz.convert.pictureHint') }}</Alert>
      <FailureAlert :failure="noKey ?? failure" />
      <ButtonRow pair align="end">
        <SecondaryButton :disabled="running" @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'wand-magic-sparkles']" :disabled="running || !target" data-testid="convert-start" @click="run">
          {{ running ? t('quiz.convert.running') : t('quiz.convert.start') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
