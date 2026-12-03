/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import type {SheetEnumeration, Written} from '@/api/generated/schema'
import {writtenItems} from './paperEntry'

/** One field per numbered line the sheet printed, in the order the things were written. */
const props = defineProps<{
  body: SheetEnumeration
}>()

const written = defineModel<Written>({required: true})

const {t} = useI18n()
const id = useId()

function write(line: number, text: string | undefined) {
  const items = Array.from({length: props.body.requiredCount}, (_, index) => written.value.items?.[index] ?? '')
  items[line] = text ?? ''
  written.value = {...written.value, items: writtenItems(items)}
}
</script>

<template>
  <ol class="space-y-2">
    <li v-for="line in body.requiredCount" :key="line" class="space-y-1">
      <label :for="`${id}-${line}`" class="text-sm">{{ t('quiz.paperEntry.line', {number: line}) }}</label>
      <TextInput :id="`${id}-${line}`" :model-value="written.items?.[line - 1] ?? ''"
                 @update:model-value="text => write(line - 1, String(text ?? ''))"/>
    </li>
  </ol>
</template>
