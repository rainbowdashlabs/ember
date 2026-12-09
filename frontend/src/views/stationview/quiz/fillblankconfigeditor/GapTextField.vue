/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import GapTextView from '@/components/quiz/GapTextView.vue'
import { gapVariantsOf, gapTextProblem, type GapTextProblem } from '@/components/quiz/gapText'

/**
 * The sentence of a gap question with its answers in square brackets, a preview of it as the learner
 * meets it with the gaps numbered, and the answers read out of the brackets. While the text cannot be
 * saved, the reason is shown under the field.
 */
const text = defineModel<string>({required: true})

const { t } = useI18n()

const PROBLEM_KEYS: Readonly<Record<GapTextProblem, string>> = {
  noGap: 'quiz.questions.config.fillNoGap',
  emptyGap: 'quiz.questions.config.fillEmptyGap',
  unknownGap: 'quiz.questions.config.fillUnknownGap',
}
const id = useId()

const answers = computed(() => gapVariantsOf(text.value).map(variants => variants.join(' / ')))
const problem = computed(() => gapTextProblem(text.value))
</script>

<template>
  <SubHeader>{{ t('quiz.questions.config.fillText') }}</SubHeader>
  <MutedText tag="p" size="sm">{{ t('quiz.questions.config.fillTextHint') }}</MutedText>
  <TextAreaInput :id="id" :model-value="text" :placeholder="t('quiz.questions.config.fillTextPlaceholder')"
                 :aria-label="t('quiz.questions.config.fillText')" @update:model-value="(v: string | undefined) => text = v ?? ''" />
  <p v-if="problem" class="text-sm text-error" role="alert" data-testid="gap-text-problem">
    {{ t(PROBLEM_KEYS[problem]) }}
  </p>
  <NeutralContainer v-if="answers.length > 0" class="space-y-2" data-testid="gap-text-preview">
    <MutedText tag="p">{{ t('quiz.questions.config.fillPreview') }}</MutedText>
    <p class="text-sm"><GapTextView :text="text"/></p>
    <MutedText tag="p">{{ t('quiz.questions.config.correctAnswers') }}</MutedText>
    <ol class="list-decimal space-y-0.5 pl-5 text-sm" data-testid="gap-answers">
      <li v-for="(answer, index) in answers" :key="index">{{ answer }}</li>
    </ol>
  </NeutralContainer>
</template>
