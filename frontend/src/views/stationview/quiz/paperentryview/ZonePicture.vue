/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import type {Point, SheetLabelTerm} from '@/api/generated/schema'
import BaseButton from '@/components/button/BaseButton.vue'
import LabelPictureFrame from '@/components/quiz/labelpicture/LabelPictureFrame.vue'
import LabelMarkerBadge from '@/components/quiz/labelpicture/LabelMarkerBadge.vue'
import {
  arrowKeyStep, centredStyle, fractionOf, nudge, PICTURE_CENTRE, type LabelPoint,
} from '@/components/quiz/labelGeometry'
import {pointOf} from './paperEntry'

/**
 * The question's picture with a pin for every term that has a point, numbered as the term. The whole
 * picture is one button: a click or tap sets the picked term's point where it lands, Enter or Space
 * sets it in the centre, and the arrow keys move it from there (Shift for larger steps).
 */
const props = defineProps<{
  questionId: number
  terms: SheetLabelTerm[]
  points: Record<string, Point>
  pickedTermId: string | null
}>()

const emit = defineEmits<{
  place: [point: LabelPoint, advance: boolean]
}>()

const {t} = useI18n()

/** The width variant of the picture, as large as the answer input draws it. */
const PICTURE_SIZE = 1024

const pins = computed(() => props.terms
    .filter(term => term.id in props.points)
    .map(term => ({id: term.id, number: term.number, point: pointOf(props.points[term.id] ?? {})})))

const pickedTerm = computed(() => props.terms.find(term => term.id === props.pickedTermId) ?? null)

function onClick(event: MouseEvent) {
  const surface = event.currentTarget
  if (!(surface instanceof HTMLElement)) return
  if (event.detail === 0) {
    emit('place', {...PICTURE_CENTRE}, false)
    return
  }
  emit('place', fractionOf(event.clientX, event.clientY, surface.getBoundingClientRect()), true)
}

function onKey(event: KeyboardEvent) {
  const written = props.pickedTermId ? props.points[props.pickedTermId] : undefined
  const point = written ? pointOf(written) : null
  const step = arrowKeyStep(event.key, event.shiftKey)
  if (!point || !step) return
  event.preventDefault()
  emit('place', nudge(point, step.x, step.y), false)
}
</script>

<template>
  <LabelPictureFrame :auth-src="quiz.questionImageUrl(questionId, PICTURE_SIZE)" :alt="t('quiz.paperEntry.pictureAlt')"
                     max-height-class="max-h-[60vh]">
    <BaseButton v-if="pickedTerm" type="button"
                class="absolute inset-0 !p-0 !rounded-theme cursor-crosshair ring-2 ring-primary/60 active:!scale-100"
                :aria-label="t('quiz.paperEntry.placePoint', {term: pickedTerm.text})"
                @click="onClick" @keydown="onKey"/>
    <div class="pointer-events-none absolute inset-0" aria-hidden="true">
      <span v-for="pin in pins" :key="pin.id" :style="centredStyle(pin.point)" class="absolute">
        <LabelMarkerBadge :number="pin.number" :selected="pin.id === pickedTermId"/>
      </span>
    </div>
  </LabelPictureFrame>
</template>
