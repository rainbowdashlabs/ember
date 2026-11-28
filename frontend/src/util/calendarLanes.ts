/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** A bar's columns in a calendar row, counted inclusively. */
export interface LaneSpan {
    start: number
    end: number
}

/**
 * Stacks bars so none is drawn on top of another: each takes the first lane whose last bar ended before
 * it starts. The spans come in the order they are placed, by their first column.
 *
 * @returns the lane of each span, in the order given
 */
export function assignLanes(spans: readonly LaneSpan[]): number[] {
    const laneEnds: number[] = []
    return spans.map(span => {
        let lane = laneEnds.findIndex(lastEnd => lastEnd < span.start)
        if (lane === -1) lane = laneEnds.length
        laneEnds[lane] = span.end
        return lane
    })
}
