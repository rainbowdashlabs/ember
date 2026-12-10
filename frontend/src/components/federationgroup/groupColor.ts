/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/**
 * The colour a federation group is drawn in, the same on every page and for every member: a hue taken from its uid,
 * at a saturation and lightness that hold white letters on light and dark backgrounds alike.
 */
export function groupColor(uid: string): string {
    let hash = 0
    for (const char of uid) hash = (hash * 31 + char.charCodeAt(0)) % 360
    return `hsl(${hash}, 55%, 42%)`
}
