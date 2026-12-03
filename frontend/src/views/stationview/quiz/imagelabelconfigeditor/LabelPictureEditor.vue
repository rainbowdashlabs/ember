/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import {useFinePointer} from '@/composables/useFinePointer'
import {LabelMode, type LabelPlace, type LabelZone} from '@/api/generated/schema'
import LabelPictureFrame from '@/components/quiz/labelpicture/LabelPictureFrame.vue'
import LabelZoneLayer from '@/components/quiz/labelpicture/LabelZoneLayer.vue'
import LabelMarkerBadge from '@/components/quiz/labelpicture/LabelMarkerBadge.vue'
import {arrowKeyStep, type LabelPoint, positionStyle} from '@/components/quiz/labelGeometry'
import {usePictureGestures} from './usePictureGestures'

/**
 * The picture of a question to label, on which its places are set, picked and moved.
 *
 * <p>The picture itself is one button: a click or tap sets a new place where it lands, and pressing it
 * from the keyboard sets one in the middle. Every place has a marker button on top, numbered by its
 * position in the list; pressing it selects the place. A selected marker moves with the arrow keys
 * (shift for large steps), leaves with Delete and lets go of the selection with Escape. Once a marker
 * is deleted, the focus goes back to the picture, so the keyboard does not lose its place on the page.
 *
 * <p>With a mouse, markers can also be dragged, and in zone mode a box dragged open on the picture
 * becomes a zone: the selected place's new zone, or a new place when none is selected. A finger gets
 * neither, because it cannot drag without scrolling the page; it moves the selected place with the
 * buttons below the picture instead.
 */
const props = defineProps<{
  places: LabelPlace[]
  mode: LabelMode
  selectedId: string | null
  localSrc?: string | null
  authSrc?: string | null
}>()

const emit = defineEmits<{
  place: [point: LabelPoint]
  drawZone: [zone: LabelZone]
  move: [placeId: string, point: LabelPoint]
  nudge: [placeId: string, step: LabelPoint]
  select: [placeId: string | null]
  remove: [placeId: string]
}>()

const {t} = useI18n()
const {finePointer} = useFinePointer()
const layer = ref<HTMLElement | null>(null)
const pictureButton = ref<InstanceType<typeof BareButton> | null>(null)

function focusPicture() {
  const element = pictureButton.value?.$el as HTMLElement | undefined
  element?.focus()
}

const gestures = usePictureGestures(layer, {
  canDrawZones: () => finePointer.value && props.mode === LabelMode.ZONES,
  canDragMarkers: () => finePointer.value,
  place: point => emit('place', point),
  drawZone: zone => emit('drawZone', zone),
  move: (placeId, point) => emit('move', placeId, point),
})

function onMarkerKey(event: KeyboardEvent, placeId: string) {
  const step = arrowKeyStep(event.key, event.shiftKey)
  if (step) {
    event.preventDefault()
    emit('nudge', placeId, step)
  } else if (event.key === 'Delete') {
    event.preventDefault()
    emit('remove', placeId)
    focusPicture()
  } else if (event.key === 'Escape') {
    emit('select', null)
  }
}
</script>

<template>
  <LabelPictureFrame :local-src="localSrc" :auth-src="authSrc" :alt="t('quiz.questions.config.imageLabel.pictureAlt')">
    <LabelZoneLayer v-if="mode === LabelMode.ZONES" :places="places" :selected-id="selectedId" :drawing="gestures.drawing.value"/>
    <BareButton
        ref="pictureButton"
        class="absolute inset-0 h-full w-full cursor-crosshair rounded-theme touch-manipulation"
        :aria-label="t('quiz.questions.config.imageLabel.addPlaceOnPicture')"
        @pointerdown="gestures.pictureDown"
        @pointermove="gestures.pictureMove"
        @pointerup="gestures.pictureUp"
        @pointercancel="gestures.pictureCancel"
        @click="gestures.pictureClick"
    />
    <div ref="layer" class="pointer-events-none absolute inset-0">
      <BareButton
          v-for="(place, index) in places"
          :key="place.id"
          :style="positionStyle(place)"
          :aria-label="t('quiz.questions.config.imageLabel.placeNumber', {number: index + 1})"
          :aria-pressed="place.id === selectedId"
          :class="finePointer ? 'cursor-grab' : 'cursor-pointer'"
          class="pointer-events-auto absolute -translate-x-1/2 -translate-y-1/2 rounded-full p-1 focus-visible:outline-2 focus-visible:outline-secondary"
          @pointerdown="(event: PointerEvent) => gestures.markerDown(event, place.id)"
          @pointermove="gestures.markerMove"
          @pointerup="gestures.markerUp"
          @pointercancel="gestures.markerUp"
          @click.stop="emit('select', place.id)"
          @keydown="(event: KeyboardEvent) => onMarkerKey(event, place.id)"
      >
        <LabelMarkerBadge :number="index + 1" :selected="place.id === selectedId"/>
      </BareButton>
    </div>
  </LabelPictureFrame>
</template>
