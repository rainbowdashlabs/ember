/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Point, SheetLabelTerm} from '@/api/generated/schema'
import RadioInput from '@/components/input/toggle/RadioInput.vue'
import IconButton from '@/components/button/IconButton.vue'
import MutedText from '@/components/typography/MutedText.vue'

/** The numbered terms, one of them picked to be placed next, each showing whether it has a point. */
defineProps<{
  terms: SheetLabelTerm[]
  points: Record<string, Point>
}>()

const picked = defineModel<string | null>('picked', {required: true})

const emit = defineEmits<{
  clear: [termId: string]
}>()

const {t} = useI18n()
const id = useId()
</script>

<template>
  <ul class="space-y-1" role="radiogroup">
    <li v-for="term in terms" :key="term.id" class="flex items-center gap-2">
      <RadioInput :id="`${id}-${term.id}`" :model-value="picked ?? undefined" :value="term.id" :name="id"
                  @update:model-value="value => picked = value ?? null"/>
      <label :for="`${id}-${term.id}`" class="flex-1 text-sm">({{ term.number }}) {{ term.text }}</label>
      <template v-if="term.id in points">
        <MutedText>{{ t('quiz.paperEntry.pointSet') }}</MutedText>
        <IconButton :icon="['fas', 'xmark']" :label="t('quiz.paperEntry.clearPoint', {term: term.text})"
                    @click="emit('clear', term.id)"/>
      </template>
    </li>
  </ul>
</template>
