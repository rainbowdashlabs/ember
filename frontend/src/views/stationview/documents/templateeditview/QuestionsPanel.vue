/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DragList from '@/components/input/DragList.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {Placeholder, TemplateQuestion, TemplateQuestionKind} from '@/api/generated/schema'
import {moveWithin} from '@/util/reorder'
import type {TemplateDraft} from './templateDraft'
import QuestionRow from './QuestionRow.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {QUESTION_KINDS, namedAnswers, newQuestion} from './templateQuestions'

/**
 * What a template asks the person generating a document: a text, a date, a number, one of a few
 * entries or a tick, each within the limits the template sets. The template names
 * each answer as a placeholder of its own, in a letter's text, on a PDF's field or in a form field of
 * the PDF. A tick prints as a ticked or an empty box and ticks a check field.
 *
 * <p>A suggestion fills the answer in advance for the member chosen, and it is the answer wherever
 * nobody is asked: in self service, in a run over many members and on an appointment's copy. A check
 * whose suggestion names a yes or no question of the profile follows the member's data until the
 * person generating ticks or clears it.
 *
 * <p>Questions no text of the template names any more can be removed together, after a confirmation that lists
 * them; what counts as named is {@link namedAnswers}. The editor saves the change with the rest.
 */
const draft = defineModel<TemplateDraft>({required: true})

defineProps<{
  /** What a suggestion can name: the owner's values, never an answer. */
  placeholders: Placeholder[]
}>()

const {t} = useI18n()

const named = computed(() => namedAnswers(draft.value))
const unused = computed(() => draft.value.questions.filter((_, index) => !named.value[index]))

const {show: showRemoveUnused, target: removing, request: requestRemoveUnused, confirm: removeUnused} =
  useConfirmAction<TemplateQuestion[]>({
    onConfirm: async questions => {
      draft.value.questions = draft.value.questions.filter(question => !questions.includes(question))
    },
  })

function add(kind: TemplateQuestionKind) {
  draft.value.questions = [...draft.value.questions, newQuestion(kind, draft.value.questions)]
}

function remove(index: number) {
  draft.value.questions = draft.value.questions.filter((_, at) => at !== index)
}

function reorder(from: number, to: number) {
  draft.value.questions = moveWithin(draft.value.questions, from, to)
}

function takenBesides(index: number): string[] {
  return draft.value.questions.filter((_, at) => at !== index).map(question => question.key)
}
</script>

<template>
  <NeutralContainer class="space-y-4" data-testid="template-questions">
    <SubHeader>{{ t('documentTemplates.questions.title') }}</SubHeader>
    <MutedText size="sm" tag="p">{{ t('documentTemplates.questions.hint') }}</MutedText>
    <EmptyState v-if="draft.questions.length === 0">{{ t('documentTemplates.questions.empty') }}</EmptyState>
    <DragList :items="draft.questions" :key-fn="(_, index) => index" @reorder="reorder">
      <template #default="{item, index}">
        <QuestionRow :model-value="item" :placeholders="placeholders" :legal="draft.legal" :taken="takenBesides(index)"
                     :named="named[index] ?? false" class="mb-4 border-b border-(--border) pb-4"
                     @update:model-value="question => draft.questions[index] = question" @remove="remove(index)"/>
      </template>
    </DragList>
    <ButtonRow>
      <SecondaryButton v-for="kind in QUESTION_KINDS" :key="kind" :icon="['fas', 'plus']" :data-testid="`template-question-add-${kind}`"
                       @click="add(kind)">
        {{ t(`documentTemplates.questions.add.${kind}`) }}
      </SecondaryButton>
      <SecondaryButton v-if="unused.length > 0" :icon="['fas', 'broom']" data-testid="template-questions-remove-unused"
                       @click="requestRemoveUnused(unused)">
        {{ t('documentTemplates.questions.removeUnused') }}
      </SecondaryButton>
    </ButtonRow>
    <ConfirmDeleteModal v-model="showRemoveUnused" :title="t('documentTemplates.questions.removeUnused')"
                        :message="t('documentTemplates.questions.removeUnusedMessage')"
                        :confirm-label="t('documentTemplates.questions.removeUnusedConfirm')"
                        confirm-test-id="template-questions-remove-unused-confirm" @confirm="removeUnused">
      <ul class="list-disc space-y-1 pl-5" data-testid="template-questions-unused">
        <li v-for="(question, at) in removing ?? []" :key="at">{{ question.label || question.key }}</li>
      </ul>
    </ConfirmDeleteModal>
  </NeutralContainer>
</template>
