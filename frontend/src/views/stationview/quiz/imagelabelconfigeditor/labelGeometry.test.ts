/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {
    arrowKeyStep,
    clampFraction,
    DEFAULT_RADIUS,
    defaultZoneAt,
    fractionOf,
    MAX_RADIUS,
    MIN_RADIUS,
    NUDGE_STEP,
    NUDGE_STEP_LARGE,
    nudge,
    positionStyle,
    resizeZone,
    travelledBeyondThreshold,
    zoneFromCorners,
} from './labelGeometry'

describe('clampFraction', () => {
    it('keeps values on the picture', () => {
        expect(clampFraction(-0.2)).toBe(0)
        expect(clampFraction(0.4)).toBe(0.4)
        expect(clampFraction(1.3)).toBe(1)
        expect(clampFraction(Number.NaN)).toBe(0)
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

describe('nudge', () => {
    it('moves a point and stops at the edge', () => {
        expect(nudge({x: 0.5, y: 0.5}, 0.1, -0.1)).toEqual({x: 0.6, y: 0.4})
        expect(nudge({x: 0.995, y: 0.005}, 0.01, -0.01)).toEqual({x: 1, y: 0})
    })
})

describe('zoneFromCorners', () => {
    it('fills the box between two corners in any order', () => {
        const zone = zoneFromCorners({x: 0.6, y: 0.8}, {x: 0.2, y: 0.4})
        expect(zone?.x).toBeCloseTo(0.4)
        expect(zone?.y).toBeCloseTo(0.6)
        expect(zone?.rx).toBeCloseTo(0.2)
        expect(zone?.ry).toBeCloseTo(0.2)
    })

    it('refuses a box too small to hold an ellipse', () => {
        expect(zoneFromCorners({x: 0.5, y: 0.5}, {x: 0.505, y: 0.9})).toBeNull()
        expect(zoneFromCorners({x: 0.5, y: 0.5}, {x: 0.5, y: 0.5})).toBeNull()
    })
})

describe('defaultZoneAt', () => {
    it('centres a small ellipse on the point', () => {
        expect(defaultZoneAt({x: 0.3, y: 0.7})).toEqual({x: 0.3, y: 0.7, rx: DEFAULT_RADIUS, ry: DEFAULT_RADIUS})
    })
})

describe('resizeZone', () => {
    it('changes each radius and holds it between the limits', () => {
        const zone = {x: 0.5, y: 0.5, rx: 0.1, ry: 0.1}
        const resized = resizeZone(zone, 0.05, -0.05)
        expect(resized.rx).toBeCloseTo(0.15)
        expect(resized.ry).toBeCloseTo(0.05)
        expect(resizeZone(zone, 1, -1)).toEqual({x: 0.5, y: 0.5, rx: MAX_RADIUS, ry: MIN_RADIUS})
    })
})

describe('positionStyle', () => {
    it('places by percent of the box', () => {
        expect(positionStyle({x: 0.25, y: 1})).toEqual({left: '25%', top: '100%'})
    })
})

describe('travelledBeyondThreshold', () => {
    it('distinguishes a click from a drag by distance', () => {
        expect(travelledBeyondThreshold(0, 0, 2, 2)).toBe(false)
        expect(travelledBeyondThreshold(0, 0, 3, 4)).toBe(true)
    })
})

describe('arrowKeyStep', () => {
    it('maps arrows to small steps and large ones with shift', () => {
        expect(arrowKeyStep('ArrowUp', false)).toEqual({x: 0, y: -NUDGE_STEP})
        expect(arrowKeyStep('ArrowRight', true)).toEqual({x: NUDGE_STEP_LARGE, y: 0})
        expect(arrowKeyStep('Enter', false)).toBeNull()
    })
})
