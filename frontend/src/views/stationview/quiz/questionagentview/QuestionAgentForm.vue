/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { AI_WRITTEN_TYPES } from '@/components/quiz/aiWrittenTypes'
import type { DifficultyRange, QuizCategory, QuizQuestionType } from '@/api/generated/schema'
import type { Failure } from '@/util/failure'
import AgentScopeFields from './AgentScopeFields.vue'
import WikiDocumentPicker from '@/components/agent/WikiDocumentPicker.vue'
import type { PickedDocument } from '@/components/agent/pickedDocuments'

/** What the start dialog asks the agent for, before the AI provider is added. */
export interface AgentOrder {
  topic: string | null
  categoryId: number | null
  documents: string[]
  count: number
  difficultyMin: number | null
  difficultyMax: number | null
  types: QuizQuestionType[]
  note: string | null
  generalKnowledge: boolean
}

/**
 * The start dialog of the question agent: a topic or picked wiki documents, how many questions of which types at
 * which difficulty, a note for the agent, and whether general knowledge may fill in where the wiki has nothing.
 */
const props = defineProps<{
  catalogDifficulty: DifficultyRange | null | undefined
  /** The categories the questions may go into; the agent may pick another of them per question. */
  categories: readonly QuizCategory[]
  starting: boolean
  failure: Failure | null
}>()

const emit = defineEmits<{
  start: [order: AgentOrder]
}>()

const { t } = useI18n()

const topic = ref('')
const category = ref('')
const documents = ref<PickedDocument[]>([])
const count = ref(10)
const difficulty = ref<DifficultyRange>({min: props.catalogDifficulty?.min ?? null, max: props.catalogDifficulty?.max ?? null})
const types = ref<QuizQuestionType[]>([...AI_WRITTEN_TYPES])
const note = ref('')
const generalKnowledge = ref(false)

const ready = computed(() => (topic.value.trim().length > 0 || documents.value.length > 0)
  && types.value.length > 0 && count.value >= 1 && count.value <= 30)

function start() {
  emit('start', {
    topic: topic.value.trim() || null,
    categoryId: category.value ? Number(category.value) : null,
    documents: documents.value.map(document => document.ref),
    count: count.value,
    difficultyMin: difficulty.value.min ?? null,
    difficultyMax: difficulty.value.max ?? null,
    types: types.value,
    note: note.value.trim() || null,
    generalKnowledge: generalKnowledge.value,
  })
}
</script>

<template>
  <form class="space-y-4" data-testid="agent-start-form" @submit.prevent="start">
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.topic') }}</FieldLabel>
      <TextInput v-model="topic" :placeholder="t('agent.start.topicPlaceholder')" data-testid="agent-topic" />
    </div>
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.documents') }}</FieldLabel>
      <FieldHint>{{ t('agent.start.documentsHint') }}</FieldHint>
      <WikiDocumentPicker v-model="documents" />
    </div>
    <AgentScopeFields
      v-model:category="category"
      v-model:count="count"
      v-model:difficulty="difficulty"
      v-model:types="types"
      :categories="categories"
    />
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.note') }}</FieldLabel>
      <TextAreaInput v-model="note" :placeholder="t('agent.start.notePlaceholder')" />
    </div>
    <div class="space-y-1">
      <FieldLabel inline>
        <ToggleInput v-model="generalKnowledge" data-testid="agent-general-knowledge" />
        {{ t('agent.start.generalKnowledge') }}
      </FieldLabel>
      <FieldHint>{{ t('agent.start.generalKnowledgeHint') }}</FieldHint>
    </div>
    <FailureAlert :failure="failure"/>
    <PrimaryButton type="submit" :disabled="!ready || starting" data-testid="agent-start">
      <Spinner v-if="starting" size="sm" class="mr-1"/>
      {{ t('agent.start.start') }}
    </PrimaryButton>
  </form>
</template>
