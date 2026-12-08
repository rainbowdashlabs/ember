/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import { diffPartClass, wordDiff } from '@/util/wordDiff'

/**
 * The explanation a rewritten question brings, beside the one it has: the changed words marked, the new text open
 * to correction, and a box to keep the old one instead.
 */
const take = defineModel<boolean>('take', {required: true})
const explanation = defineModel<string>('explanation', {required: true})

const props = defineProps<{
  /** The explanation the question has now. */
  current: string
  /** The explanation the AI wrote with the new wording. */
  proposed: string
}>()

const { t } = useI18n()

const parts = computed(() => wordDiff(props.current, props.proposed))
</script>

<template>
  <div class="space-y-2 rounded-theme border border-(--border) p-3 text-sm" data-testid="regeneration-explanation">
    <FieldLabel inline>
      <CheckboxInput v-model="take" data-testid="regeneration-explanation-take" />
      {{ t('quiz.regenerate.takeExplanation') }}
    </FieldLabel>
    <p class="whitespace-pre-wrap">
      <span v-for="(part, index) in parts" :key="index" :class="diffPartClass(part)" :data-kind="part.kind">{{ part.text }}</span>
    </p>
    <TextAreaInput
      v-if="take"
      :model-value="explanation"
      :aria-label="t('quiz.questions.explanation')"
      @update:model-value="(value: string | undefined) => explanation = value ?? ''"
    />
  </div>
</template>
