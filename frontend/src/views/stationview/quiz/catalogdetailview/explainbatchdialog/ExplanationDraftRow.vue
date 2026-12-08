/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import MutedText from '@/components/typography/MutedText.vue'

/**
 * One drafted explanation under review: the question, the explanation it has now, and the draft, which can be
 * corrected before it is taken.
 */
const accepted = defineModel<boolean>('accepted', {required: true})
const draft = defineModel<string>('draft', {required: true})

defineProps<{
  title: string
  /** The explanation the question has now, empty for none. */
  current: string
}>()

const { t } = useI18n()
</script>

<template>
  <div class="space-y-2 rounded-lg border border-(--border) p-3" :class="accepted ? '' : 'opacity-60'" data-testid="explanation-draft">
    <label class="flex items-start gap-2 font-medium">
      <CheckboxInput v-model="accepted" class="mt-1" data-testid="explanation-draft-accept" />
      <span>{{ title }}</span>
    </label>
    <MutedText v-if="current" tag="p" size="sm" class="line-through">{{ current }}</MutedText>
    <TextAreaInput
      :model-value="draft"
      :aria-label="t('quiz.questions.explanation')"
      :disabled="!accepted"
      @update:model-value="(value: string | undefined) => draft = value ?? ''"
    />
  </div>
</template>
