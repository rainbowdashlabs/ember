/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {type Ref, watch} from 'vue'
import {endFollowingStart, instantToLocalInput} from '@/util/format'

/**
 * Moves an end along with its start, so a span keeps its length when only its start is changed. Both
 * refs hold `datetime-local` values.
 *
 * <p>Changing only the day of an appointment used to leave the end on the old day, and the form then
 * refused the appointment for ending before it begins until the end was changed as well.
 *
 * <p>For state the caller owns, not for props: a reload may change both props at once. The watch runs
 * synchronously, so code that sets a start and then its own end keeps the end it set.
 *
 * @param start the start the end follows
 * @param end   the end that moves with it
 */
export function useEndFollowsStart(start: Ref<string | undefined>, end: Ref<string | undefined>) {
  const follow = endFollower(() => end.value, moved => (end.value = moved))
  watch(start, (now, before) => follow(before, now), {flush: 'sync'})
}

/**
 * The step that moves an end after its start was changed, for a caller that changes the start itself and
 * can run the step right there, such as fields bound to a value they do not own.
 *
 * <p>The start is followed from the last moment that was a whole date. A year typed digit by digit
 * passes through years like 0002 and 0202 on the way to 2027, and moving the end through those would
 * leave it somewhere no calendar shows.
 *
 * @param readEnd  reads the end that moves with its start
 * @param writeEnd writes the moved end
 * @returns a step taking the start before and after a change
 */
export function endFollower(
    readEnd: () => string | undefined,
    writeEnd: (moved: string) => void,
): (before?: string, now?: string) => void {
  let anchor = ''
  return (before, now) => {
    if (wholeMoment(before)) anchor = before
    if (!wholeMoment(now)) return
    const from = anchor
    anchor = now
    const end = readEnd()
    if (!from || !end) return
    const moved = endFollowingStart(from, now, end)
    if (moved) writeEnd(instantToLocalInput(moved))
  }
}

/** Whether a value names a moment with a four-digit year, rather than one caught halfway through typing. */
export function wholeMoment(value?: string): value is string {
  return !!value && Number(value.slice(0, 4)) >= 1000 && !Number.isNaN(new Date(value).getTime())
}
