/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * Splits one line of CSV into its cells. A cell in double quotes may hold the delimiter, and two
 * double quotes inside it stand for one; the quotes themselves are not part of the cell.
 *
 * @param line      the line, without its line break
 * @param delimiter what separates the cells
 * @return the cells as written, untrimmed
 */
export function splitCsvLine(line: string, delimiter: string): string[] {
    const cells: string[] = []
    let value = ''
    let quoted = false
    for (let at = 0; at < line.length; at++) {
        const c = line[at]
        if (quoted) {
            if (c === '"' && line[at + 1] === '"') { value += '"'; at++ }
            else if (c === '"') quoted = false
            else value += c
        } else if (c === '"') {
            quoted = true
        } else if (c === delimiter) {
            cells.push(value)
            value = ''
        } else {
            value += c
        }
    }
    cells.push(value)
    return cells
}
