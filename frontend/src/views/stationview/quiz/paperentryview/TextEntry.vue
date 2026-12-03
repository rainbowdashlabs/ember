/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import type {Written} from '@/api/generated/schema'

/** The text written on the lines of a free answer or under a picture to describe. */
defineProps<{
  lines?: number
}>()

const written = defineModel<Written>({required: true})

const {t} = useI18n()
const id = useId()

function write(text: string | undefined) {
  written.value = {...written.value, text: text ?? ''}
}
</script>

<template>
  <div class="space-y-1">
    <label :for="id" class="text-sm">{{ t('quiz.paperEntry.textWritten') }}</label>
    <TextAreaInput :id="id" :model-value="written.text ?? ''" :rows="lines ?? 3" @update:model-value="write"/>
  </div>
</template>
