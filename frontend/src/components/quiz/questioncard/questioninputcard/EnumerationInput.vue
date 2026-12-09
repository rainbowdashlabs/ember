/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import {expectedCount} from '@/components/quiz/enumerationItems'

/**
 * One numbered field per item an enumeration expects, so nobody has to know how to separate the answers. The answer
 * is kept as its fields joined by line breaks, one item each, the form the server grades.
 */
const props = defineProps<{
  config: Record<string, unknown>
  disabled?: boolean
  label: string
}>()

const text = defineModel<string>({required: true})

const {t} = useI18n()

const count = computed(() => Math.max(1, expectedCount(((props.config.answers as string[] | undefined) ?? []).length, props.config.requiredCount as number | undefined)))

const fields = computed(() => {
  const lines = text.value.split('\n')
  return Array.from({length: Math.max(count.value, lines.length)}, (_, index) => lines[index] ?? '')
})

function setField(index: number, value: string | undefined) {
  const next = [...fields.value]
  next[index] = (value ?? '').replace(/\n/g, ' ')
  text.value = next.join('\n').replace(/\n+$/, '')
}
</script>

<template>
  <ol class="space-y-2" data-testid="enumeration-input">
    <li v-for="(field, index) in fields" :key="index" class="flex items-center gap-2">
      <span class="w-6 shrink-0 text-right text-sm text-(--text-muted)">{{ index + 1 }}.</span>
      <TextInput
        class="flex-1 text-sm"
        :model-value="field"
        :disabled="disabled"
        :aria-label="t('quiz.attempt.enumerationField', {label, number: index + 1})"
        data-testid="enumeration-input-field"
        @update:model-value="value => setField(index, value)"
      />
    </li>
  </ol>
</template>
