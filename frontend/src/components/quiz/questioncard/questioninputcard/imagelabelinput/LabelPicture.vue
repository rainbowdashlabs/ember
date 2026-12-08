/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {nextTick, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import AuthImage from '@/components/display/AuthImage.vue'
import BaseButton from '@/components/button/BaseButton.vue'
import {LabelMode} from '@/api/generated/schema'
import LabelMarker from './LabelMarker.vue'
import LabelPin from './LabelPin.vue'
import {PICTURE_CENTRE, pointInBox, type LabelPoint} from '@/components/quiz/labelGeometry'
import {pointOf, termOnMarker, type LabelAnswer, type LabelTerm, type LabelView} from './imageLabel'

/**
 * The picture of a labelling question with its markers or pins laid over it.
 *
 * <p>The box around the picture is exactly as large as the picture as it is drawn, so every position
 * is a percentage of that box and follows the picture at any width. The markers and pins appear once
 * the picture has loaded, because before that the box has no size. With zones and a term picked, the
 * whole picture becomes one button: a click puts the term where the pointer is, and the keyboard puts
 * it in the centre, from where the arrow keys move it. Escape on any of its buttons lets go of a pick.
 */
const props = defineProps<{
  authSrc: string | null
  directSrc: string | null
  view: LabelView
  answer: LabelAnswer
  termsById: ReadonlyMap<string, LabelTerm>
  pickedTermId: string | null
  draggingTermId: string | null
  disabled: boolean
}>()

const emit = defineEmits<{
  place: [placeId: string]
  placeAt: [point: LabelPoint, byKeyboard: boolean]
  takeBack: [termId: string]
  move: [termId: string, event: KeyboardEvent]
  dragStart: [event: PointerEvent, termId: string]
  cancel: []
}>()

const {t} = useI18n()

const frame = ref<HTMLElement | null>(null)
const loaded = ref(false)
watch(() => [props.authSrc, props.directSrc], () => { loaded.value = false })

function termOn(placeId: string): LabelTerm | null {
  const termId = termOnMarker(props.answer, placeId)
  return termId ? props.termsById.get(termId) ?? null : null
}

function pinsOf(): {term: LabelTerm; point: LabelPoint}[] {
  return [...props.termsById.values()]
    .map(term => ({term, point: pointOf(props.answer, term.id)}))
    .filter((pin): pin is {term: LabelTerm; point: LabelPoint} => pin.point !== null && pin.term.id !== props.draggingTermId)
}

/** The point of the picture under a pointer in the viewport, or null when it is outside the picture. */
function pointAt(clientX: number, clientY: number): LabelPoint | null {
  return frame.value ? pointInBox(clientX, clientY, frame.value.getBoundingClientRect()) : null
}

function onZoneClick(event: MouseEvent) {
  const byKeyboard = event.detail === 0
  const point = byKeyboard ? {...PICTURE_CENTRE} : pointAt(event.clientX, event.clientY)
  if (point) emit('placeAt', point, byKeyboard)
}

/** Moves the focus to the pin of a term, once it is drawn. */
async function focusPin(termId: string) {
  await nextTick()
  const pin = frame.value?.querySelector<HTMLElement>(`[data-label-pin="${CSS.escape(termId)}"]`)
  pin?.focus()
}

defineExpose({pointAt, focusPin})
</script>

<template>
  <div ref="frame" class="relative mx-auto w-fit max-w-full select-none">
    <img v-if="directSrc" :src="directSrc" alt="" class="block h-auto max-h-[75vh] w-auto max-w-full rounded-lg" draggable="false" @load="loaded = true"/>
    <AuthImage v-else-if="authSrc" :src="authSrc" alt="" class="block h-auto max-h-[75vh] w-auto max-w-full rounded-lg" draggable="false" @load="loaded = true"/>
    <template v-if="loaded">
      <BaseButton
        v-if="view.mode === LabelMode.ZONES && pickedTermId && !disabled"
        :aria-label="t('quiz.labelInput.zoneTarget', {term: termsById.get(pickedTermId)?.text ?? ''})"
        class="absolute inset-0 z-0 !p-0 !rounded-lg cursor-crosshair ring-2 ring-primary/60 active:!scale-100"
        @click="onZoneClick"
        @keydown.esc="emit('cancel')"
      />
      <LabelMarker
        v-for="(marker, index) in view.places"
        :key="marker.id"
        :marker="marker"
        :neighbours="view.places"
        :number="index + 1"
        :term="termOn(marker.id)"
        :awaiting-term="pickedTermId !== null"
        :hidden="termOnMarker(answer, marker.id) === draggingTermId"
        :disabled="disabled"
        @place="emit('place', marker.id)"
        @take-back="emit('takeBack', termOnMarker(answer, marker.id) ?? '')"
        @drag-start="(event) => emit('dragStart', event, termOnMarker(answer, marker.id) ?? '')"
        @cancel="emit('cancel')"
      />
      <LabelPin
        v-for="pin in pinsOf()"
        :key="pin.term.id"
        :term="pin.term"
        :point="pin.point"
        :neighbours="pinsOf().map(other => other.point)"
        :disabled="disabled"
        @take-back="emit('takeBack', pin.term.id)"
        @move="(event) => emit('move', pin.term.id, event)"
        @drag-start="(event) => emit('dragStart', event, pin.term.id)"
        @cancel="emit('cancel')"
      />
    </template>
  </div>
</template>
