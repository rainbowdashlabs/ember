/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {DEFAULT_RADIUS, defaultZoneAt, MAX_RADIUS, MIN_RADIUS, resizeZone, zoneFromCorners} from './labelGeometry'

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
