/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/** Marks a box of the edit mode with the field it answers, which is what makes boxes of one column a column. */
const COLUMN_ATTRIBUTE = 'data-value-column'

/**
 * How far a key moves within a column: enter one row on and with shift one back. The arrows do the same in a line of
 * text only, since a number, a day and a choice are changed with them. An answer of several lines keeps all of them.
 */
function rowsMovedBy(event: KeyboardEvent): number {
    if (event.target instanceof HTMLTextAreaElement || event.isComposing) return 0
    if (event.key === 'Enter') return event.shiftKey ? -1 : 1
    const inText = event.target instanceof HTMLInputElement && event.target.type === 'text'
    if (!inText) return 0
    if (event.key === 'ArrowDown') return 1
    return event.key === 'ArrowUp' ? -1 : 0
}

/**
 * Moves the focus to the same column of another row, past the rows whose member is not asked the field.
 *
 * @param event the key pressed in a box; it does nothing else where it moves the focus
 * @param cell  the marked element the box is in
 */
export function moveInColumn(event: KeyboardEvent, cell: HTMLElement) {
    const rows = rowsMovedBy(event)
    const table = cell.closest('table')
    if (rows === 0 || !table) return
    event.preventDefault()
    const column = [...table.querySelectorAll<HTMLElement>(`[${COLUMN_ATTRIBUTE}="${cell.getAttribute(COLUMN_ATTRIBUTE)}"]`)]
    const box = column[column.indexOf(cell) + rows]?.querySelector<HTMLElement>('input, select')
    box?.focus()
    if (box instanceof HTMLInputElement && box.type === 'text') box.select()
}
