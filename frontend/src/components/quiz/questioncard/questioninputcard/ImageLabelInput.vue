/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import {LabelMode, type QuizQuestionRead} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import {useFinePointer} from '@/composables/useFinePointer'
import LabelPicture from './imagelabelinput/LabelPicture.vue'
import LabelTermList from './imagelabelinput/LabelTermList.vue'
import {useTermDrag, type TermDrag} from './imagelabelinput/useTermDrag'
import {
  placeAtPoint,
  placeOnMarker,
  pointOf,
  removePlacement,
  toLabelView,
  type LabelAnswer,
} from './imagelabelinput/imageLabel'
import {arrowKeyStep, nudge, PICTURE_CENTRE, type LabelPoint} from '@/components/quiz/labelGeometry'

/**
 * Answers a labelling question: terms are put on the numbered markers of the picture, or at the right
 * point of it when the places are zones.
 *
 * <p>Every way in leads to the same answer. A tap or click picks a term and a second one puts it on a
 * marker or a point; with a mouse or a pen a term can be carried there directly. On the keyboard the
 * terms and markers are buttons, and with zones a picked term lands in the centre with the focus on it,
 * from where the arrow keys move it (Shift for larger steps). A placed term is taken back to the list by
 * clicking it or by carrying it off the picture, and Escape lets go of a picked term. What happened is
 * announced to screen readers in a live region.
 *
 * <p>The configuration comes in either shape: the view a test hands out or the full one of training and
 * the public teaser, which {@link toLabelView} turns into the view.
 */
const props = defineProps<{
  question: Pick<QuizQuestionRead, 'id' | 'imageUrl'>
  config: Record<string, unknown>
  disabled: boolean
  directImageSrc?: string | null
}>()

const answer = defineModel<LabelAnswer>('answer', {required: true})

const {t} = useI18n()
const {finePointer} = useFinePointer()

/** The width variant of the picture: it is the input itself, so it is drawn large. */
const PICTURE_SIZE = 1024

const view = computed(() => toLabelView(props.config))
const termsById = computed<ReadonlyMap<string, {id: string; text: string}>>(() => new Map(view.value.terms.map(term => [term.id, term])))
const unplacedTerms = computed(() => view.value.terms.filter(term => !(term.id in answer.value.placements)))
const authSrc = computed(() => props.question.imageUrl ? quiz.questionImageUrl(props.question.id, PICTURE_SIZE) : null)
const hasPicture = computed(() => Boolean(props.directImageSrc || authSrc.value))
const zones = computed(() => view.value.mode === LabelMode.ZONES)

const picked = ref<string | null>(null)
const announcement = ref('')
const picture = ref<InstanceType<typeof LabelPicture> | null>(null)

watch(view, () => { picked.value = null })

const {drag, start: startDrag, consumeClick} = useTermDrag(finePointer, dropTerm)

function textOf(termId: string): string {
  return termsById.value.get(termId)?.text ?? ''
}

function commit(next: LabelAnswer, message: string) {
  answer.value = next
  announcement.value = message
  picked.value = null
}

function putAt(termId: string, point: LabelPoint, focus: boolean) {
  commit(placeAtPoint(answer.value, termId, point), t('quiz.labelInput.announcePlaced', {term: textOf(termId)}))
  if (focus) picture.value?.focusPin(termId)
}

function putOn(termId: string, placeId: string) {
  const number = view.value.places.findIndex(place => place.id === placeId) + 1
  commit(placeOnMarker(answer.value, termId, placeId), t('quiz.labelInput.announceOnMarker', {term: textOf(termId), number}))
}

function onPick(termId: string, byKeyboard: boolean) {
  if (props.disabled || consumeClick()) return
  if (zones.value && byKeyboard) {
    putAt(termId, {...PICTURE_CENTRE}, true)
    return
  }
  picked.value = picked.value === termId ? null : termId
  announcement.value = picked.value ? t('quiz.labelInput.announcePicked', {term: textOf(termId)}) : ''
}

function onPlace(placeId: string) {
  if (props.disabled || !picked.value) return
  putOn(picked.value, placeId)
}

function onPlaceAt(point: LabelPoint, byKeyboard: boolean) {
  if (props.disabled || !picked.value) return
  putAt(picked.value, point, byKeyboard)
}

function returnToList(termId: string) {
  commit(removePlacement(answer.value, termId), t('quiz.labelInput.announceReturned', {term: textOf(termId)}))
}

function onTakeBack(termId: string) {
  if (props.disabled || consumeClick() || !termId) return
  returnToList(termId)
}

function onMove(termId: string, event: KeyboardEvent) {
  const point = pointOf(answer.value, termId)
  const step = arrowKeyStep(event.key, event.shiftKey)
  if (props.disabled || !point || !step) return
  event.preventDefault()
  answer.value = placeAtPoint(answer.value, termId, nudge(point, step.x, step.y))
}

/** Lets go of a picked term without placing it. */
function cancelPick() {
  if (!picked.value) return
  picked.value = null
  announcement.value = ''
}

function onDragStart(event: PointerEvent, termId: string) {
  if (!props.disabled && termId) startDrag(event, termId)
}

/**
 * Puts a carried term where it was let go: on the marker under the pointer, or at the point of the
 * picture. A placed term let go outside the picture goes back to the list; one from the list stays there.
 */
function dropTerm({termId, clientX, clientY}: TermDrag) {
  const point = picture.value?.pointAt(clientX, clientY) ?? null
  if (!point) {
    if (termId in answer.value.placements) returnToList(termId)
    return
  }
  if (zones.value) {
    putAt(termId, point, false)
    return
  }
  const marker = document.elementFromPoint(clientX, clientY)?.closest<HTMLElement>('[data-label-marker]')
  const placeId = marker?.dataset.labelMarker
  if (placeId) putOn(termId, placeId)
}
</script>

<template>
  <div class="space-y-3">
    <MutedText v-if="!hasPicture" tag="p">{{ t('quiz.labelInput.noPicture') }}</MutedText>
    <template v-else>
      <MutedText tag="p">{{ zones ? t('quiz.labelInput.hintZones') : t('quiz.labelInput.hintMarkers') }}</MutedText>
      <div class="flex flex-col gap-4 lg:flex-row lg:items-start">
        <div class="min-w-0 lg:flex-1">
          <LabelPicture
            ref="picture"
            :auth-src="authSrc"
            :direct-src="directImageSrc ?? null"
            :view="view"
            :answer="answer"
            :terms-by-id="termsById"
            :picked-term-id="picked"
            :dragging-term-id="drag?.termId ?? null"
            :disabled="disabled"
            @place="onPlace"
            @place-at="onPlaceAt"
            @take-back="onTakeBack"
            @move="onMove"
            @drag-start="onDragStart"
            @cancel="cancelPick"
          />
        </div>
        <LabelTermList
          class="lg:w-60 lg:shrink-0"
          :terms="unplacedTerms"
          :picked-term-id="picked"
          :disabled="disabled"
          @pick="onPick"
          @drag-start="onDragStart"
          @cancel="cancelPick"
        />
      </div>
    </template>
    <p class="sr-only" role="status" aria-live="polite">{{ announcement }}</p>
    <Teleport to="body">
      <div
        v-if="drag"
        class="fixed z-50 pointer-events-none rounded-theme border border-primary bg-bg-light dark:bg-bg-dark px-2 py-1 text-xs text-(--text) shadow-lg"
        :style="{left: `${drag.clientX}px`, top: `${drag.clientY}px`, transform: 'translate(-50%, -120%)'}"
      >
        {{ textOf(drag.termId) }}
      </div>
    </Teleport>
  </div>
</template>
