/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/**
 * The geometry of a labelling picture, shared by the editor that sets the places and the input that
 * puts the terms on them: every position is a fraction of the picture's width and height, read from
 * the box the picture is drawn in.
 */

/** A point on the picture, as fractions of its width and height. */
export type LabelPoint = {x: number; y: number}

/** The box the picture takes on the screen, as `getBoundingClientRect` returns it. */
export type PictureBox = {left: number; top: number; width: number; height: number}

/** How far one press of an arrow moves a point, as a fraction of the picture. */
export const NUDGE_STEP = 0.01

/** How far one press of an arrow moves a point while shift is held. */
export const NUDGE_STEP_LARGE = 0.05

/** How many pixels a pointer has to travel before a press counts as dragging rather than a click. */
export const DRAG_THRESHOLD_PX = 4

/** The centre of the picture. */
export const PICTURE_CENTRE: Readonly<LabelPoint> = {x: 0.5, y: 0.5}

/**
 * Holds a value within the picture: below zero becomes zero, above one becomes one, and a value that
 * is not a finite number becomes the centre.
 */
export function clampFraction(value: number): number {
    if (!Number.isFinite(value)) return 0.5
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

/** Where on the picture a pointer is, or null when it is outside the box or the box has no size. */
export function pointInBox(clientX: number, clientY: number, box: PictureBox): LabelPoint | null {
    if (box.width <= 0 || box.height <= 0) return null
    const inside = clientX >= box.left && clientX <= box.left + box.width
        && clientY >= box.top && clientY <= box.top + box.height
    return inside ? fractionOf(clientX, clientY, box) : null
}

/** Moves a point by the given fractions and keeps it on the picture. */
export function nudge(point: LabelPoint, dx: number, dy: number): LabelPoint {
    return {x: clampFraction(point.x + dx), y: clampFraction(point.y + dy)}
}

/** Which way an arrow key moves a point, or null for any other key. Shift moves it in large steps. */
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

/** Whether a pointer travelled far enough from where it went down to count as dragging. */
export function travelledBeyondThreshold(fromX: number, fromY: number, toX: number, toY: number): boolean {
    return Math.hypot(toX - fromX, toY - fromY) >= DRAG_THRESHOLD_PX
}

/** The style that puts something at a point of the picture, relative to the box drawn over it. */
export function positionStyle(point: LabelPoint): Record<string, string> {
    return {left: `${point.x * 100}%`, top: `${point.y * 100}%`}
}

/** The style that centres something on a point of the picture. */
export function centredStyle(point: LabelPoint): Record<string, string> {
    return {...positionStyle(point), transform: 'translate(-50%, -50%)'}
}

/** An ellipse on the picture: its centre and its two radii, all as fractions of the picture. */
export type ZoneEllipse = {x: number; y: number; rx: number; ry: number}

/**
 * Whether a point lies inside a zone, its border included. A zone without width or height holds no
 * point. This is the same test the server grades a pin with.
 */
export function zoneContains(zone: ZoneEllipse, point: LabelPoint): boolean {
    if (zone.rx <= 0 || zone.ry <= 0) return false
    const dx = (point.x - zone.x) / zone.rx
    const dy = (point.y - zone.y) / zone.ry
    return dx * dx + dy * dy <= 1
}
