/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it} from 'vitest'
import {moveInColumn} from './columnNavigation'

/** Three rows with a text and a day column, where the member of the second row is not asked the text. */
const TABLE = `<table><tbody>
  <tr><td><div data-value-column="1"><input id="text-1" type="text"></div></td><td><div data-value-column="2"><input id="day-1" type="date"></div></td></tr>
  <tr><td></td><td><div data-value-column="2"><input id="day-2" type="date"></div></td></tr>
  <tr><td><div data-value-column="1"><input id="text-3" type="text"></div></td><td><div data-value-column="2"><textarea id="lines-3"></textarea></div></td></tr>
</tbody></table>`

function press(id: string, key: string, shiftKey = false): KeyboardEvent {
    const box = document.getElementById(id)!
    box.focus()
    const event = new KeyboardEvent('keydown', {key, shiftKey, cancelable: true, bubbles: true})
    const cell = box.closest<HTMLElement>('[data-value-column]')!
    cell.addEventListener('keydown', pressed => moveInColumn(pressed as KeyboardEvent, cell), {once: true})
    box.dispatchEvent(event)
    return event
}

describe('moveInColumn', () => {
    beforeEach(() => { document.body.innerHTML = TABLE })

    it('goes to the next row of the same column with enter, past a row without a box', () => {
        press('text-1', 'Enter')
        expect(document.activeElement?.id).toBe('text-3')
    })

    it('goes back with shift and enter, and with the arrows in a line of text', () => {
        press('text-3', 'Enter', true)
        expect(document.activeElement?.id).toBe('text-1')

        press('text-1', 'ArrowDown')
        expect(document.activeElement?.id).toBe('text-3')
        press('text-3', 'ArrowUp')
        expect(document.activeElement?.id).toBe('text-1')
    })

    it('leaves the arrows to a day, which is changed with them', () => {
        const event = press('day-1', 'ArrowDown')

        expect(event.defaultPrevented).toBe(false)
        expect(document.activeElement?.id).toBe('day-1')
        press('day-1', 'Enter')
        expect(document.activeElement?.id).toBe('day-2')
    })

    it('leaves enter to an answer of several lines, and stays in the last row', () => {
        expect(press('lines-3', 'Enter').defaultPrevented).toBe(false)

        press('text-3', 'Enter')
        expect(document.activeElement?.id).toBe('text-3')
    })
})
