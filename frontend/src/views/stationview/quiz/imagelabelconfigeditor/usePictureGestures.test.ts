/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {usePictureGestures} from './usePictureGestures'

function pictureLayer(): HTMLElement {
    const layer = document.createElement('div')
    layer.getBoundingClientRect = () => ({left: 0, top: 0, width: 200, height: 100, right: 200, bottom: 100, x: 0, y: 0, toJSON: () => ({})})
    return layer
}

function pointer(type: string, clientX: number, clientY: number): PointerEvent {
    return new PointerEvent(type, {clientX, clientY, button: 0, pointerId: 1})
}

function click(clientX: number, clientY: number, detail = 1): MouseEvent {
    return new MouseEvent('click', {clientX, clientY, detail})
}

function setup(fine = true) {
    const handlers = {
        canDrawZones: () => fine,
        canDragMarkers: () => fine,
        place: vi.fn(),
        drawZone: vi.fn(),
        move: vi.fn(),
    }
    const gestures = usePictureGestures(ref(pictureLayer()), handlers)
    return {gestures, handlers}
}

describe('usePictureGestures on the picture', () => {
    it('places where a click lands, as fractions of the picture', () => {
        const {gestures, handlers} = setup()
        gestures.pictureDown(pointer('pointerdown', 50, 25))
        gestures.pictureUp(pointer('pointerup', 51, 25))
        gestures.pictureClick(click(51, 25))
        expect(handlers.place).toHaveBeenCalledWith({x: 0.255, y: 0.25})
        expect(handlers.drawZone).not.toHaveBeenCalled()
    })

    it('places in the middle when pressed from the keyboard', () => {
        const {gestures, handlers} = setup()
        gestures.pictureClick(click(0, 0, 0))
        expect(handlers.place).toHaveBeenCalledWith({x: 0.5, y: 0.5})
    })

    it('draws a zone from a dragged box and swallows the click that follows', () => {
        const {gestures, handlers} = setup()
        gestures.pictureDown(pointer('pointerdown', 20, 20))
        gestures.pictureMove(pointer('pointermove', 100, 80))
        expect(gestures.drawing.value).not.toBeNull()
        gestures.pictureUp(pointer('pointerup', 100, 80))
        gestures.pictureClick(click(100, 80))
        expect(handlers.drawZone).toHaveBeenCalledTimes(1)
        expect(handlers.place).not.toHaveBeenCalled()
        expect(gestures.drawing.value).toBeNull()
    })

    it('draws nothing from a dragged box too small for a zone', () => {
        const {gestures, handlers} = setup()
        gestures.pictureDown(pointer('pointerdown', 20, 20))
        gestures.pictureMove(pointer('pointermove', 21, 80))
        gestures.pictureUp(pointer('pointerup', 21, 80))
        gestures.pictureClick(click(21, 80))
        expect(handlers.drawZone).not.toHaveBeenCalled()
        expect(handlers.place).not.toHaveBeenCalled()
    })

    it('forgets a box whose pointer was cancelled', () => {
        const {gestures, handlers} = setup()
        gestures.pictureDown(pointer('pointerdown', 20, 20))
        gestures.pictureMove(pointer('pointermove', 100, 80))
        gestures.pictureCancel()
        expect(gestures.drawing.value).toBeNull()
        gestures.pictureUp(pointer('pointerup', 100, 80))
        expect(handlers.drawZone).not.toHaveBeenCalled()
    })

    it('draws no box without a mouse', () => {
        const {gestures, handlers} = setup(false)
        gestures.pictureDown(pointer('pointerdown', 20, 20))
        gestures.pictureMove(pointer('pointermove', 100, 80))
        gestures.pictureUp(pointer('pointerup', 100, 80))
        gestures.pictureClick(click(100, 80))
        expect(handlers.drawZone).not.toHaveBeenCalled()
        expect(handlers.place).toHaveBeenCalledWith({x: 0.5, y: 0.8})
    })
})

describe('usePictureGestures on a marker', () => {
    it('does not move a marker before the pointer travels past the threshold', () => {
        const {gestures, handlers} = setup()
        gestures.markerDown(pointer('pointerdown', 100, 50), 'p1')
        gestures.markerMove(pointer('pointermove', 102, 51))
        expect(handlers.move).not.toHaveBeenCalled()
        gestures.markerMove(pointer('pointermove', 140, 50))
        gestures.markerMove(pointer('pointermove', 101, 50))
        expect(handlers.move).toHaveBeenCalledTimes(2)
        expect(handlers.move).toHaveBeenLastCalledWith('p1', {x: 0.505, y: 0.5})
        gestures.markerUp()
        gestures.markerMove(pointer('pointermove', 180, 50))
        expect(handlers.move).toHaveBeenCalledTimes(2)
    })

    it('does not drag a marker without a mouse', () => {
        const {gestures, handlers} = setup(false)
        gestures.markerDown(pointer('pointerdown', 100, 50), 'p1')
        gestures.markerMove(pointer('pointermove', 180, 50))
        expect(handlers.move).not.toHaveBeenCalled()
    })
})
