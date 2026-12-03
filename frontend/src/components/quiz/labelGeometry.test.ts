/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {
    arrowKeyStep,
    centredStyle,
    clampFraction,
    fractionOf,
    NUDGE_STEP,
    NUDGE_STEP_LARGE,
    nudge,
    pointInBox,
    positionStyle,
    travelledBeyondThreshold,
    zoneContains,
} from './labelGeometry'

describe('clampFraction', () => {
    it('keeps values on the picture and puts what is not a number at the centre', () => {
        expect(clampFraction(-0.2)).toBe(0)
        expect(clampFraction(0.4)).toBe(0.4)
        expect(clampFraction(1.3)).toBe(1)
        expect(clampFraction(Number.NaN)).toBe(0.5)
        expect(clampFraction(Number.POSITIVE_INFINITY)).toBe(0.5)
    })
})

describe('fractionOf', () => {
    const box = {left: 100, top: 50, width: 400, height: 200}

    it('reads a pointer as fractions of the drawn box, whatever its size', () => {
        expect(fractionOf(300, 100, box)).toEqual({x: 0.5, y: 0.25})
        expect(fractionOf(100, 250, box)).toEqual({x: 0, y: 1})
    })

    it('puts a pointer outside the box on its nearest edge', () => {
        expect(fractionOf(0, 400, box)).toEqual({x: 0, y: 1})
        expect(fractionOf(900, 0, box)).toEqual({x: 1, y: 0})
    })

    it('yields the corner for a box without size', () => {
        expect(fractionOf(10, 10, {left: 0, top: 0, width: 0, height: 0})).toEqual({x: 0, y: 0})
    })
})

describe('pointInBox', () => {
    const box = {left: 100, top: 50, width: 200, height: 100}

    it('reads a pointer inside the box as fractions of it', () => {
        expect(pointInBox(150, 75, box)).toEqual({x: 0.25, y: 0.25})
        expect(pointInBox(300, 150, box)).toEqual({x: 1, y: 1})
    })

    it('yields nothing outside the box or for a box without size', () => {
        expect(pointInBox(99, 75, box)).toBeNull()
        expect(pointInBox(150, 151, box)).toBeNull()
        expect(pointInBox(150, 75, {...box, width: 0})).toBeNull()
    })
})

describe('nudge', () => {
    it('moves a point and stops at the edge', () => {
        expect(nudge({x: 0.5, y: 0.5}, 0.1, -0.1)).toEqual({x: 0.6, y: 0.4})
        expect(nudge({x: 0.995, y: 0.005}, 0.01, -0.01)).toEqual({x: 1, y: 0})
    })
})

describe('arrowKeyStep', () => {
    it('maps arrows to small steps and large ones with shift', () => {
        expect(arrowKeyStep('ArrowUp', false)).toEqual({x: 0, y: -NUDGE_STEP})
        expect(arrowKeyStep('ArrowRight', true)).toEqual({x: NUDGE_STEP_LARGE, y: 0})
        expect(arrowKeyStep('Enter', false)).toBeNull()
    })
})

describe('travelledBeyondThreshold', () => {
    it('distinguishes a click from a drag by distance', () => {
        expect(travelledBeyondThreshold(0, 0, 2, 2)).toBe(false)
        expect(travelledBeyondThreshold(0, 0, 3, 4)).toBe(true)
    })
})

describe('positionStyle and centredStyle', () => {
    it('places by percent of the box, and centres on the point when asked', () => {
        expect(positionStyle({x: 0.25, y: 1})).toEqual({left: '25%', top: '100%'})
        expect(centredStyle({x: 0.25, y: 1})).toEqual({left: '25%', top: '100%', transform: 'translate(-50%, -50%)'})
    })
})

describe('zoneContains', () => {
    const zone = {x: 0.5, y: 0.5, rx: 0.2, ry: 0.1}

    it('holds the centre and the points on the border', () => {
        expect(zoneContains(zone, {x: 0.5, y: 0.5})).toBe(true)
        expect(zoneContains(zone, {x: 0.7, y: 0.5})).toBe(true)
        expect(zoneContains(zone, {x: 0.5, y: 0.6})).toBe(true)
    })

    it('leaves out a point inside the bounding box but outside the ellipse', () => {
        expect(zoneContains(zone, {x: 0.68, y: 0.58})).toBe(false)
        expect(zoneContains(zone, {x: 0.5, y: 0.61})).toBe(false)
    })

    it('holds nothing when a radius is zero', () => {
        expect(zoneContains({...zone, rx: 0}, {x: 0.5, y: 0.5})).toBe(false)
    })
})
