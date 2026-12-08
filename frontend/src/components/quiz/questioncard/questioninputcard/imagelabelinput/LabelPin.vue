/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import BaseButton from '@/components/button/BaseButton.vue'
import {centredStyle, type LabelPoint} from '@/components/quiz/labelGeometry'
import {chipStyle, type LabelTerm} from './imageLabel'

/**
 * A term put at a point of the picture: a dot on the point and the term beside it.
 *
 * <p>The term is a button. Clicking it takes the term back to the list; while it has the focus the
 * arrow keys move it, and with a mouse it can be carried to another point.
 */
defineProps<{
  term: LabelTerm
  point: LabelPoint
  disabled: boolean
  /** The other points on the picture, which limit how wide the chip may get. */
  neighbours?: LabelPoint[]
}>()

const emit = defineEmits<{
  takeBack: []
  move: [event: KeyboardEvent]
  dragStart: [event: PointerEvent]
  cancel: []
}>()

const {t} = useI18n()
</script>

<template>
  <span
    class="absolute z-10 h-3 w-3 rounded-full border-2 border-white bg-primary shadow pointer-events-none"
    :style="centredStyle(point)"
  />
  <BaseButton
    :data-label-pin="term.id"
    :disabled="disabled"
    :aria-label="t('quiz.labelInput.pin', {term: term.text})"
    :style="chipStyle(point, neighbours)"
    class="absolute z-20 !py-0.5 !px-2 text-xs !whitespace-normal leading-tight text-center border border-primary bg-bg-light dark:bg-bg-dark text-(--text) shadow select-none"
    @click="emit('takeBack')"
    @keydown="emit('move', $event)"
    @pointerdown="emit('dragStart', $event)"
    @keydown.esc="emit('cancel')"
  >
    <span class="line-clamp-2 break-words">{{ term.text }}</span>
  </BaseButton>
</template>
