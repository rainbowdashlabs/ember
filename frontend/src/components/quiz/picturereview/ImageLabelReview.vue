/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {LabelMode} from '@/api/generated/schema'
import LabelPictureFrame from '@/components/quiz/labelpicture/LabelPictureFrame.vue'
import LabelZoneLayer from '@/components/quiz/labelpicture/LabelZoneLayer.vue'
import LabelMarkerLayer from '@/components/quiz/labelpicture/LabelMarkerLayer.vue'
import type {LabelPoint} from '@/components/quiz/labelGeometry'
import type {LabelAnswer} from '../questioncard/questioninputcard/imagelabelinput/imageLabel'
import ReviewChip from './ReviewChip.vue'
import LabelTermRow from './LabelTermRow.vue'
import {readLabelSolution, reviewLabelTerms} from './pictureReview'

/**
 * A labelling answer held against the solution, as the grading page and training show it.
 *
 * <p>The picture carries the numbered places (and their zones in zone mode) and every term the learner
 * put on it: beside its marker, or on a pin at the point it was put, green when it counts and red when
 * it does not. Below it every term is listed with where the learner put it and, when that was wrong or
 * nowhere, where it belongs. A wrong term the learner used is marked wrong like any other. Without a
 * picture the list stands on its own.
 *
 * <p>The picture comes from a public address as `directSrc` on public surfaces, otherwise as `authSrc`
 * through the signed-in loader.
 */
const props = defineProps<{
  config: Record<string, unknown>
  answer: LabelAnswer
  authSrc: string | null
  directSrc?: string | null
}>()

const {t} = useI18n()

const solution = computed(() => readLabelSolution(props.config))
const zones = computed(() => solution.value.mode === LabelMode.ZONES)
const review = computed(() => reviewLabelTerms(solution.value, props.answer))
const hasPicture = computed(() => Boolean(props.directSrc || props.authSrc))

/** The terms drawn on the picture, each at its marker or at the point of its pin. */
const chips = computed(() => review.value.flatMap(entry => {
  const given = entry.given
  let point: LabelPoint | undefined
  if (given.kind === 'point') point = given.point
  else if (given.kind === 'marker') point = solution.value.places[given.number - 1]
  return point ? [{id: entry.term.id, text: entry.term.text, point, correct: entry.outcome === 'correct', pin: given.kind === 'point'}] : []
}))
</script>

<template>
  <div class="space-y-3">
    <LabelPictureFrame
      v-if="hasPicture"
      :local-src="directSrc ?? null"
      :auth-src="authSrc"
      :alt="t('quiz.pictureReview.pictureAlt')"
      max-height-class="max-h-[60vh]"
    >
      <LabelZoneLayer v-if="zones" :places="solution.places"/>
      <LabelMarkerLayer :places="solution.places"/>
      <div class="pointer-events-none absolute inset-0" aria-hidden="true">
        <ReviewChip
          v-for="chip in chips"
          :key="chip.id"
          :text="chip.text"
          :point="chip.point"
          :neighbours="chips.map(other => other.point)"
          :correct="chip.correct"
          :pin="chip.pin"
        />
      </div>
    </LabelPictureFrame>
    <ul class="space-y-1">
      <LabelTermRow v-for="entry in review" :key="entry.term.id" :entry="entry" :zones="zones"/>
    </ul>
  </div>
</template>
