/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NumberInput from '@/components/input/number/NumberInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {GenerationShape, QuizQuestionType} from '@/api/generated/schema'
import {shapeFieldsOf, shapeFits, type RangePart, type ShapeField, type TogglePart} from './generationShape'

/**
 * The parts a question of one type is built of, as small from-to fields and switches on one wrapping line. A range
 * shown only with a switch on hides while it is off. A hint appears while the parts cannot be sent.
 */
const shape = defineModel<GenerationShape>({required: true})

const props = defineProps<{
  type: QuizQuestionType
}>()

const {t} = useI18n()

const fields = computed(() => shapeFieldsOf(props.type)
  .filter(field => field.kind === 'toggle' || !field.shownWith || !!shape.value[field.shownWith]))

const fits = computed(() => shapeFits(props.type, shape.value))

function rangeOf(part: RangePart) {
  return shape.value[part] ?? {}
}

function setRange(part: RangePart, end: 'min' | 'max', value: number | undefined) {
  shape.value = {...shape.value, [part]: {...rangeOf(part), [end]: value}}
}

function setToggle(part: TogglePart, value: boolean) {
  shape.value = {...shape.value, [part]: value}
}

function keyOf(field: ShapeField): string {
  return `${field.kind}-${field.part}`
}
</script>

<template>
  <div v-if="fields.length > 0" class="space-y-1" data-testid="generation-shape">
    <div class="flex flex-wrap items-center gap-x-4 gap-y-2 text-sm">
      <div v-for="field in fields" :key="keyOf(field)" class="flex items-center gap-1.5" :data-testid="`shape-${field.part}`">
        <template v-if="field.kind === 'range'">
          <span>{{ t(`quiz.ai.shape.${field.part}`) }}</span>
          <NumberInput :model-value="rangeOf(field.part).min" class="w-14" :aria-label="t('quiz.ai.shape.from', {part: t(`quiz.ai.shape.${field.part}`)})"
                       @update:model-value="(v: number | undefined) => setRange(field.part, 'min', v)" />
          <MutedText size="sm">{{ t('quiz.ai.shape.to') }}</MutedText>
          <NumberInput :model-value="rangeOf(field.part).max" class="w-14" :aria-label="t('quiz.ai.shape.until', {part: t(`quiz.ai.shape.${field.part}`)})"
                       @update:model-value="(v: number | undefined) => setRange(field.part, 'max', v)" />
        </template>
        <template v-else>
          <ToggleInput :model-value="!!shape[field.part]" @update:model-value="(v: boolean) => setToggle(field.part, v)" />
          <span>{{ t(`quiz.ai.shape.${field.part}`) }}</span>
        </template>
      </div>
    </div>
    <p v-if="!fits" class="text-xs text-error" data-testid="generation-shape-unfit">{{ t('quiz.ai.shape.unfit') }}</p>
  </div>
</template>
