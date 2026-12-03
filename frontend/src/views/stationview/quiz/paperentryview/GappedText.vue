/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {SheetGapPart} from '@/api/generated/schema'

/** The text of a gapped question as printed, every gap shown with its number to find its field below. */
const props = defineProps<{
  parts: SheetGapPart[]
}>()

const {t} = useI18n()

const pieces = computed(() => {
  let gapNumber = 0
  return props.parts.map(part => part.gap
      ? {gap: true, text: t('quiz.paperEntry.gapMark', {number: ++gapNumber})}
      : {gap: false, text: part.text ?? ''})
})
</script>

<template>
  <p class="text-sm whitespace-pre-line">
    <template v-for="(piece, index) in pieces" :key="index">
      <strong v-if="piece.gap" class="text-primary">{{ piece.text }}</strong>
      <template v-else>{{ piece.text }}</template>
    </template>
  </p>
</template>
