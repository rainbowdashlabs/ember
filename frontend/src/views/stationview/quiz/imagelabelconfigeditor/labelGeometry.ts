/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LabelZone} from '@/api/generated/schema'
import {clampFraction, type LabelPoint} from '@/components/quiz/labelGeometry'

/** How much one press of a size button widens or narrows a zone. */
export const RESIZE_STEP = 0.01

/** The smallest radius a zone keeps, so it never shrinks to nothing. */
export const MIN_RADIUS = 0.01

/** The largest radius a zone takes, which lets it span the whole picture. */
export const MAX_RADIUS = 0.5

/** The radius a zone starts with when it is set by a tap rather than drawn. */
export const DEFAULT_RADIUS = 0.08

/**
 * The ellipse that fills the box between two corners, or null when the box is too narrow or too low to
 * hold one. Both corners lie on the picture, so the ellipse does too.
 */
export function zoneFromCorners(a: LabelPoint, b: LabelPoint): LabelZone | null {
    const rx = Math.abs(b.x - a.x) / 2
    const ry = Math.abs(b.y - a.y) / 2
    if (rx < MIN_RADIUS || ry < MIN_RADIUS) return null
    return {x: clampFraction((a.x + b.x) / 2), y: clampFraction((a.y + b.y) / 2), rx, ry}
}

/** The zone a place set by a tap starts with: a small ellipse around that point. */
export function defaultZoneAt(point: LabelPoint): LabelZone {
    return {x: clampFraction(point.x), y: clampFraction(point.y), rx: DEFAULT_RADIUS, ry: DEFAULT_RADIUS}
}

/** Widens or narrows a zone, holding each radius between the smallest and the largest a zone takes. */
export function resizeZone(zone: LabelZone, drx: number, dry: number): LabelZone {
    return {...zone, rx: clampRadius(zone.rx + drx), ry: clampRadius(zone.ry + dry)}
}

function clampRadius(radius: number): number {
    return Math.min(MAX_RADIUS, Math.max(MIN_RADIUS, radius))
}
