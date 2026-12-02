/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, type Ref} from 'vue'
import type {LabelZone} from '@/api/generated/schema'
import {fractionOf, type LabelPoint, travelledBeyondThreshold} from '@/components/quiz/labelGeometry'
import {zoneFromCorners} from './labelGeometry'

/** What the picture editor does with the gestures it recognises. */
export type PictureGestureHandlers = {
    /** Whether a mouse may draw a zone as a box on the picture. */
    canDrawZones: () => boolean
    /** Whether a mouse may drag the markers. */
    canDragMarkers: () => boolean
    place: (point: LabelPoint) => void
    drawZone: (zone: LabelZone) => void
    move: (placeId: string, point: LabelPoint) => void
}

type PointerStart = {clientX: number; clientY: number}

/** Keeps the pointer's moves coming to the element it went down on, even once it leaves it. */
function capturePointer(event: PointerEvent) {
    const target = event.currentTarget as Element | null
    target?.setPointerCapture?.(event.pointerId)
}

/**
 * Reads clicks, taps and mouse drags on a picture as edits of its places.
 *
 * <p>A click or tap on the picture sets a place there; activated from the keyboard it sets one in the
 * middle. With a mouse, a box dragged open on the picture becomes a zone, and a marker dragged moves
 * its place. A press that travels only a few pixels stays a click, so a shaky hand still selects a
 * marker or sets a place rather than dragging it. Every position is read against the box of `layer`,
 * which covers exactly the picture.
 */
export function usePictureGestures(layer: Ref<HTMLElement | null>, handlers: PictureGestureHandlers) {
    const boxStart = ref<LabelPoint | null>(null)
    const boxEnd = ref<LabelPoint | null>(null)
    const drawing = computed(() => (boxStart.value && boxEnd.value ? zoneFromCorners(boxStart.value, boxEnd.value) : null))
    let boxPointer: PointerStart | null = null
    let skipNextClick = false
    let markerDrag: (PointerStart & {placeId: string; moved: boolean}) | null = null

    function pointOf(event: PointerStart): LabelPoint {
        const box = layer.value?.getBoundingClientRect()
        return box ? fractionOf(event.clientX, event.clientY, box) : {x: 0.5, y: 0.5}
    }

    function pictureDown(event: PointerEvent) {
        if (!handlers.canDrawZones() || event.button !== 0) return
        boxPointer = event
        boxStart.value = pointOf(event)
        boxEnd.value = boxStart.value
        capturePointer(event)
    }

    function pictureMove(event: PointerEvent) {
        if (boxPointer) boxEnd.value = pointOf(event)
    }

    function pictureUp(event: PointerEvent) {
        if (!boxPointer) return
        const dragged = travelledBeyondThreshold(boxPointer.clientX, boxPointer.clientY, event.clientX, event.clientY)
        const zone = dragged ? drawing.value : null
        pictureCancel()
        if (!dragged) return
        skipNextClick = true
        if (zone) handlers.drawZone(zone)
    }

    function pictureCancel() {
        boxPointer = null
        boxStart.value = null
        boxEnd.value = null
    }

    function pictureClick(event: MouseEvent) {
        if (skipNextClick) {
            skipNextClick = false
            return
        }
        handlers.place(event.detail === 0 ? {x: 0.5, y: 0.5} : pointOf(event))
    }

    function markerDown(event: PointerEvent, placeId: string) {
        event.stopPropagation()
        if (!handlers.canDragMarkers() || event.button !== 0) return
        markerDrag = {clientX: event.clientX, clientY: event.clientY, placeId, moved: false}
        capturePointer(event)
    }

    function markerMove(event: PointerEvent) {
        if (!markerDrag) return
        if (!markerDrag.moved && !travelledBeyondThreshold(markerDrag.clientX, markerDrag.clientY, event.clientX, event.clientY)) return
        markerDrag.moved = true
        handlers.move(markerDrag.placeId, pointOf(event))
    }

    function markerUp() {
        markerDrag = null
    }

    return {drawing, pictureDown, pictureMove, pictureUp, pictureCancel, pictureClick, markerDown, markerMove, markerUp}
}
