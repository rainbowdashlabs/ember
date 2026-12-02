#!/usr/bin/env node
/**
 * End-to-End Date Linter
 *
 * The end-to-end stories run against a real server on the real clock. A story that writes a fixed
 * day works until that day has passed, then fails without anything in the product having changed:
 * an appointment on a passed day drops out of the list, a lending on it is refused, a deadline
 * before it has closed. Every day a story uses is therefore counted from today with the helpers in
 * e2e/fixtures/stationDay.ts, and the day the page shows is built from it with displayedDay.
 *
 * Both spellings are refused, `yyyy-MM-dd` as the forms take it and `dd.MM.yyyy` as the pages
 * show it. Doc comments may still name a day, since they describe and never reach the browser.
 *
 * Exit code 1 if a story names a fixed day.
 */

import {readFileSync} from 'fs'
import {sep} from 'path'
import {walk, GREEN, RESET, BOLD, createReporter} from './lint-utils.mjs'

const reporter = createReporter()

const E2E = new URL('../e2e', import.meta.url).pathname

/** What Playwright writes next to the stories and nobody commits. */
const SKIPPED_DIRECTORIES = ['results', 'playwright-report', 'node_modules']

const FIXED_DAYS = [
    /\b(?:19|20)\d{2}-[01]\d-[0-3]\d\b/,
    /\b[0-3]\d\.[01]\d\.(?:19|20)\d{2}\b/,
]

/**
 * Whether a line is part of a comment, which describes the story and never reaches the browser.
 *
 * @param line the line as it stands in the file
 */
function isComment(line) {
    const trimmed = line.trimStart()
    return trimmed.startsWith('*') || trimmed.startsWith('/*') || trimmed.startsWith('//')
}

function check(file) {
    const lines = readFileSync(file, 'utf-8').split('\n')
    for (let i = 0; i < lines.length; i++) {
        if (isComment(lines[i])) continue
        const found = FIXED_DAYS.map(pattern => pattern.exec(lines[i])).find(Boolean)
        if (!found) continue
        reporter.error(
            file,
            i + 1,
            `Fixed day ${found[0]}. Count it from today with stationDayAhead, and use displayedDay for the day a page shows.`,
        )
    }
}

const stories = walk(E2E, '.ts').filter(file =>
    !SKIPPED_DIRECTORIES.some(directory => file.includes(`${sep}${directory}${sep}`)))
stories.forEach(check)

if (reporter.errors.length === 0 && reporter.warnings.length === 0) {
    console.log(`\n${GREEN}${BOLD}End-to-end date lint passed.${RESET} ${stories.length} files name no fixed day.\n`)
} else {
    reporter.print()
    reporter.exit()
}
