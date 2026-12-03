/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import PointsPerCorrectField from './PointsPerCorrectField.vue'
import GapTextField from './fillblankconfigeditor/GapTextField.vue'
import { useQuestionConfigList } from './useQuestionConfigList'
import { gapTextProblem } from '@/components/quiz/gapText'

/**
 * Writes a gap question: the whole sentence with every answer in square brackets, the wrong words of
 * its word list, and whether the learner chooses from that list. The server reads the answers out of
 * the brackets, so `valid` is false while the text has no bracketed answer or an empty one.
 */
const { t } = useI18n()

const config = defineModel<Record<string, unknown>>('config', {required: true})
const valid = defineModel<boolean>('valid', {default: true})

const distractors = useQuestionConfigList(config, 'distractors')
const text = computed(() => (config.value.text as string | undefined) ?? '')

watch(text, value => { valid.value = gapTextProblem(value) === null }, {immediate: true})

function updateConfig(patch: Record<string, unknown>) {
  config.value = { ...config.value, ...patch }
}
</script>

<template>
  <PointsPerCorrectField :model-value="(config.pointsPerCorrect as number) || 1"
                         @update:model-value="v => updateConfig({ pointsPerCorrect: v })"/>
  <GapTextField :model-value="text" @update:model-value="value => updateConfig({ text: value })"/>
  <SubHeader>{{ t('quiz.questions.config.distractors') }}</SubHeader>
  <p class="text-xs text-(--text-muted)">{{ t('quiz.questions.config.distractorsHint') }}</p>
  <div class="space-y-2">
    <div v-for="(word, idx) in distractors.items.value" :key="'d'+idx" class="flex items-center gap-2">
      <TextInput :model-value="word" class="flex-1" @update:model-value="(v: string | undefined) => distractors.update(idx, v ?? '')" />
      <DeleteButton @click="distractors.remove(idx)" />
    </div>
    <SecondaryButton @click="distractors.add"><font-awesome-icon :icon="['fas', 'plus']" class="mr-1" />{{ t('quiz.questions.config.addDistractor') }}</SecondaryButton>
  </div>
  <FieldLabel inline class="mt-3">
    <ToggleInput :model-value="(config.useDropdown as boolean) ?? false" @update:model-value="(v: boolean) => updateConfig({ useDropdown: v })" />
    {{ t('quiz.questions.config.useDropdown') }}
  </FieldLabel>
  <p class="text-xs text-(--text-muted)">{{ t('quiz.questions.config.useDropdownHint') }}</p>
</template>
