/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LabelZone} from '@/api/generated/schema'

/** A point on the picture, as fractions of its width and height. */
export type LabelPoint = {x: number; y: number}

/** The box the picture takes on the screen, as `getBoundingClientRect` returns it. */
export type PictureBox = {left: number; top: number; width: number; height: number}

/** How far one press of an arrow moves a place, as a fraction of the picture. */
export const NUDGE_STEP = 0.01

/** How far one press of an arrow moves a place while shift is held. */
export const NUDGE_STEP_LARGE = 0.05

/** How much one press of a size button widens or narrows a zone. */
export const RESIZE_STEP = 0.01

/** The smallest radius a zone keeps, so it never shrinks to nothing. */
export const MIN_RADIUS = 0.01

/** The largest radius a zone takes, which lets it span the whole picture. */
export const MAX_RADIUS = 0.5

/** The radius a zone starts with when it is set by a tap rather than drawn. */
export const DEFAULT_RADIUS = 0.08

/** How many pixels a pointer has to travel before a press counts as dragging rather than a click. */
export const DRAG_THRESHOLD_PX = 4

/**
 * Holds a value within the picture: below zero becomes zero, above one becomes one, and a value that
 * is not a number becomes zero.
 */
export function clampFraction(value: number): number {
    if (Number.isNaN(value)) return 0
    return Math.min(1, Math.max(0, value))
}

/**
 * Where on the picture a pointer is, as fractions of the box the picture is drawn in. A pointer outside
 * the box lands on its nearest edge, and a box without size yields the top left corner.
 */
export function fractionOf(clientX: number, clientY: number, box: PictureBox): LabelPoint {
    if (box.width <= 0 || box.height <= 0) return {x: 0, y: 0}
    return {
        x: clampFraction((clientX - box.left) / box.width),
        y: clampFraction((clientY - box.top) / box.height),
    }
}

/** Moves a point by the given fractions and keeps it on the picture. */
export function nudge(point: LabelPoint, dx: number, dy: number): LabelPoint {
    return {x: clampFraction(point.x + dx), y: clampFraction(point.y + dy)}
}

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

/** The style that puts something at a point of the picture, relative to the box drawn over it. */
export function positionStyle(point: LabelPoint): Record<string, string> {
    return {left: `${point.x * 100}%`, top: `${point.y * 100}%`}
}

/** Whether a pointer travelled far enough from where it went down to count as dragging. */
export function travelledBeyondThreshold(fromX: number, fromY: number, toX: number, toY: number): boolean {
    return Math.hypot(toX - fromX, toY - fromY) >= DRAG_THRESHOLD_PX
}

/**
 * Which way an arrow key moves a place, or null for any other key. Shift moves it in large steps.
 */
export function arrowKeyStep(key: string, shift: boolean): LabelPoint | null {
    const step = shift ? NUDGE_STEP_LARGE : NUDGE_STEP
    switch (key) {
        case 'ArrowUp':
            return {x: 0, y: -step}
        case 'ArrowDown':
            return {x: 0, y: step}
        case 'ArrowLeft':
            return {x: -step, y: 0}
        case 'ArrowRight':
            return {x: step, y: 0}
        default:
            return null
    }
}
