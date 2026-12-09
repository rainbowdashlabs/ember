/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import PointsPerCorrectField from './PointsPerCorrectField.vue'
import { useQuestionConfigList } from './useQuestionConfigList'
import { expectedItemsOf } from '@/components/quiz/enumerationItems'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import MutedText from '@/components/typography/MutedText.vue'
import { computed } from 'vue'
import { QuizQuestionType } from '@/api/generated/schema'
import {pointsPerCorrectOf} from './catalogdetailview/questionsection/questionDefaultConfig'

const { t } = useI18n()

const config = defineModel<Record<string, unknown>>('config', {required: true})

const props = withDefaults(defineProps<{
  questionType?: QuizQuestionType
}>(), {questionType: QuizQuestionType.FREE_ANSWER})

const answers = useQuestionConfigList(config, 'answers')

const enumeration = computed(() => props.questionType === QuizQuestionType.ENUMERATION)

function updateConfig(patch: Record<string, unknown>) {
  config.value = { ...config.value, ...patch }
}
</script>

<template>
  <PointsPerCorrectField :model-value="pointsPerCorrectOf(config, props.questionType)"
                         @update:model-value="v => updateConfig({ pointsPerCorrect: v })"/>
  <div class="flex items-center gap-2">
    <FieldHint>{{ t('quiz.questions.config.lines') }}</FieldHint>
    <NumberInput :model-value="(config.lines as number)" class="w-20" @update:model-value="(v: number | undefined) => updateConfig({ lines: v ?? 3 })" />
  </div>
  <template v-if="enumeration">
    <div class="flex items-center gap-2">
      <FieldHint>{{ t('quiz.questions.config.expectedItems') }}</FieldHint>
      <NumberInput :model-value="(config.requiredCount as number) || undefined" class="w-20" :placeholder="t('quiz.questions.config.expectedItemsAll')" data-testid="enumeration-expected"
                   @update:model-value="(v: number | undefined) => updateConfig({ requiredCount: v && v > 0 ? v : 0 })" />
    </div>
    <MutedText tag="p" size="sm">{{ t('quiz.questions.config.expectedItemsHint', {expected: expectedItemsOf(config), answers: answers.items.value.length}) }}</MutedText>
    <ToggleSetting :model-value="!!config.orderedRequired" :label="t('quiz.questions.config.orderedRequired')"
                   @update:model-value="(v: boolean) => updateConfig({ orderedRequired: v })" />
  </template>
  <SubHeader>{{ t('quiz.questions.config.enumerationAnswers') }}</SubHeader>
  <div class="space-y-2">
    <div v-for="(ans, idx) in answers.items.value" :key="idx" class="flex items-center gap-2">
      <span class="text-xs text-(--text-muted) shrink-0">{{ idx + 1 }}.</span>
      <TextInput :model-value="ans" class="flex-1" @update:model-value="(v: string | undefined) => answers.update(idx, v ?? '')" />
      <DeleteButton @click="answers.remove(idx)" />
    </div>
    <SecondaryButton @click="answers.add"><font-awesome-icon :icon="['fas', 'plus']" class="mr-1" />{{ t('quiz.questions.config.addAnswer') }}</SecondaryButton>
  </div>
</template>
