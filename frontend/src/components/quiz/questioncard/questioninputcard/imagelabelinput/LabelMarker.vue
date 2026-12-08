/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import BaseButton from '@/components/button/BaseButton.vue'
import {centredStyle} from '@/components/quiz/labelGeometry'
import {chipStyle, type LabelMarker, type LabelTerm} from './imageLabel'
import type {LabelPoint} from '@/components/quiz/labelGeometry'

/**
 * One numbered marker on the picture, and beside it the term put on it.
 *
 * <p>The marker is a button: with a term picked it takes that term. While a term is picked, the terms
 * already put on markers step aside so every number stays free to tap, and a filled marker turns green. The term beside it is a button too,
 * which takes the term back to the list, and with a mouse it can be carried to another marker.
 */
const props = defineProps<{
  marker: LabelMarker
  number: number
  term: LabelTerm | null
  awaitingTerm: boolean
  disabled: boolean
  hidden: boolean
  /** The other points on the picture, which limit how wide the chip may get. */
  neighbours?: LabelPoint[]
}>()

const emit = defineEmits<{
  place: []
  takeBack: []
  dragStart: [event: PointerEvent]
  cancel: []
}>()

const {t} = useI18n()

const markerLabel = computed(() => props.term
  ? t('quiz.labelInput.markerFilled', {number: props.number, term: props.term.text})
  : t('quiz.labelInput.markerEmpty', {number: props.number}))
</script>

<template>
  <BaseButton
    :data-label-marker="marker.id"
    :disabled="disabled"
    :aria-label="markerLabel"
    :title="markerLabel"
    :style="centredStyle(marker)"
    class="absolute z-10 !p-0 h-7 w-7 justify-center !rounded-full border-2 text-xs font-bold shadow"
    :class="awaitingTerm
      ? term
        ? 'border-white bg-success text-white'
        : 'border-primary bg-primary text-primary-text ring-2 ring-primary/40'
      : 'border-white bg-black/70 text-white'"
    @click="emit('place')"
    @keydown.esc="emit('cancel')"
  >
    {{ number }}
  </BaseButton>
  <BaseButton
    v-if="term && !hidden && !awaitingTerm"
    :disabled="disabled"
    :aria-label="t('quiz.labelInput.takeBackFromMarker', {number, term: term.text})"
    :style="chipStyle(marker, neighbours)"
    class="absolute z-20 !py-0.5 !px-2 text-xs !whitespace-normal leading-tight text-center border border-success bg-bg-light dark:bg-bg-dark text-(--text) shadow select-none"
    @click="emit('takeBack')"
    @pointerdown="emit('dragStart', $event)"
    @keydown.esc="emit('cancel')"
  >
    <span class="line-clamp-2 break-words">{{ term.text }}</span>
  </BaseButton>
</template>
