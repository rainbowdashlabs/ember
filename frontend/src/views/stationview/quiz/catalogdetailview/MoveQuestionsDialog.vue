/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import { quiz } from '@/api'
import type { HeldQuestion, QuizCatalog, QuizQuestion } from '@/api/generated/schema'
import { useAsyncAction } from '@/composables/useAsyncAction'

/**
 * Moves or copies the selected questions into another of the station's own catalogs. A moved question keeps its
 * history; one an active test draws from stays where it is, and the dialog names that test.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  mode: 'move' | 'copy'
  catalogId: number
  questions: QuizQuestion[]
}>()

const emit = defineEmits<{
  done: []
}>()

const { t } = useI18n()

const catalogs = ref<QuizCatalog[]>([])
const targetId = ref<number | null>(null)
const held = ref<HeldQuestion[]>([])
const finished = ref(false)
const targets = computed(() => catalogs.value.filter(catalog => catalog.id !== props.catalogId))

const { running, failure, clearError, run } = useAsyncAction(async () => {
  if (targetId.value === null) return false
  const request = {questionIds: props.questions.map(question => question.id), targetCatalogId: targetId.value}
  if (props.mode === 'move') {
    const result = await quiz.moveQuestions(props.catalogId, request)
    held.value = result.held
  } else {
    await quiz.copyQuestions(props.catalogId, request)
  }
  finished.value = true
  emit('done')
  if (held.value.length === 0) show.value = false
  return true
})

watch(show, async open => {
  if (!open) return
  clearError()
  held.value = []
  finished.value = false
  targetId.value = null
  catalogs.value = (await quiz.listCatalogs()).catalogs
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t(`quiz.move.${mode}Title`) }}</SubHeader>
      <FieldHint>{{ t(`quiz.move.${mode}Hint`, {count: questions.length}) }}</FieldHint>
      <SelectInput
        :model-value="String(targetId ?? '')"
        :aria-label="t('quiz.move.target')"
        class="w-full"
        data-testid="move-target"
        @update:model-value="value => targetId = value ? Number(value) : null"
      >
        <option value="">{{ t('quiz.move.target') }}</option>
        <option v-for="catalog in targets" :key="catalog.id" :value="String(catalog.id)">{{ catalog.name }}</option>
      </SelectInput>
      <Alert v-if="held.length > 0" variant="error" data-testid="move-held">
        <p>{{ t('quiz.move.held', {count: held.length}) }}</p>
        <p v-for="question in held" :key="question.questionId">{{ question.title }}: {{ question.tests.join(', ') }}</p>
      </Alert>
      <FailureAlert :failure="failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ finished ? t('common.close') : t('common.cancel') }}</SecondaryButton>
        <PrimaryButton
          v-if="!finished"
          :icon="mode === 'move' ? ['fas', 'arrow-right-arrow-left'] : ['fas', 'copy']"
          :disabled="running || targetId === null || questions.length === 0"
          data-testid="move-start"
          @click="run"
        >
          {{ t(`quiz.move.${mode}Action`) }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
