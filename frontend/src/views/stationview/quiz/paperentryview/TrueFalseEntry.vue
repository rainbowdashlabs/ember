/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import RadioInput from '@/components/input/toggle/RadioInput.vue'
import type {Written} from '@/api/generated/schema'

/** True or false as marked on paper, or neither when nothing was marked. */
const written = defineModel<Written>({required: true})

const {t} = useI18n()
const id = useId()

const CHOICES = ['none', 'true', 'false'] as const

const marked = computed(() => {
  if (written.value.value === true) return 'true'
  if (written.value.value === false) return 'false'
  return 'none'
})

function mark(choice: string | undefined) {
  written.value = {...written.value, value: choice === 'none' || !choice ? null : choice === 'true'}
}

function labelOf(choice: typeof CHOICES[number]): string {
  if (choice === 'true') return t('quiz.paperEntry.markedTrue')
  if (choice === 'false') return t('quiz.paperEntry.markedFalse')
  return t('quiz.paperEntry.nothingWritten')
}
</script>

<template>
  <div class="flex flex-wrap gap-4" role="radiogroup">
    <span v-for="choice in CHOICES" :key="choice" class="flex items-center gap-2">
      <RadioInput :id="`${id}-${choice}`" :model-value="marked" :value="choice" :name="id" @update:model-value="mark"/>
      <label :for="`${id}-${choice}`" class="text-sm">{{ labelOf(choice) }}</label>
    </span>
  </div>
</template>
