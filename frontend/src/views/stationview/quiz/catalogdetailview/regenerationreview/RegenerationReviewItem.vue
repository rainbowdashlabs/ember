/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import QuestionRewriteDiff from '@/components/quiz/QuestionRewriteDiff.vue'
import {ai} from '@/api'
import type {ReviewedProposal} from './regenerationReview'
import ExplanationReview from './ExplanationReview.vue'

/** One rewritten question of a batch: what changed, whether it is taken, and a way to open it in the editor. */
const accepted = defineModel<boolean>('accepted', {required: true})
const take = defineModel<boolean>('takeExplanation', {default: false})
const explanation = defineModel<string>('explanation', {default: ''})

const props = defineProps<{
  item: ReviewedProposal
}>()

const emit = defineEmits<{
  edit: []
}>()

const {t} = useI18n()

const afterConfig = computed(() => ai.generatedConfig(props.item.proposal.config))
</script>

<template>
  <li class="space-y-2 rounded-theme border border-(--border) p-3" data-testid="regeneration-review-item">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <FieldLabel inline>
        <CheckboxInput v-model="accepted" data-testid="regeneration-accept" />
        {{ t('quiz.regenerate.accept') }}
      </FieldLabel>
      <SecondaryButton compact :icon="['fas', 'pen']" data-testid="regeneration-edit" @click="emit('edit')">
        {{ t('quiz.regenerate.edit') }}
      </SecondaryButton>
    </div>
    <QuestionRewriteDiff
      :type="item.question.quizQuestionType"
      :before-title="item.question.title"
      :before-config="item.question.config ?? {}"
      :after-title="item.proposal.title"
      :after-config="afterConfig"
    />
    <ExplanationReview
      v-if="item.proposal.explanation"
      v-model:take="take"
      v-model:explanation="explanation"
      :current="item.question.explanation"
      :proposed="item.proposal.explanation"
    />
  </li>
</template>
