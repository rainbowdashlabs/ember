#!/usr/bin/env node
/**
 * Finance Wording Linter
 *
 * The finances are kept by organisations that are not always a station, such as a support association, and they
 * name the person who keeps the books the Kassenwart and the money asked back an Erstattung. Words from before
 * those choices come back easily in a new text, so the finance texts are checked for them.
 *
 * <p>Checked are the German texts under the finance keys: `finance.*`, `pages.finance-*`, `sidebar.finance*`,
 * `permissions.FINANCE_*` and `notification.finance*` of the app, the `finance*` pages of the help centre, the
 * refusals of the finances, and the finance entries of the backend's notification texts. A key path is read from
 * the nesting of the object literal, which the locale files keep one key per line.
 *
 * Exit code 1 if a finance text carries one of the words.
 */

import {readFileSync} from 'fs'
import {join} from 'path'
import {SRC, GREEN, RESET, BOLD, createReporter} from './lint-utils.mjs'

const reporter = createReporter()

/** The words that do not belong in a finance text, each with what to write instead. */
const FORBIDDEN = [
    {pattern: /wache/i, instead: 'Organisation, Partnerorganisation, or a neutral word'},
    {pattern: /kassenführ/i, instead: 'Kassenwart'},
    {pattern: /auslage/i, instead: 'Erstattung'},
    {pattern: /einreich|eingereicht/i, instead: 'beantragen or beantragt'},
    {pattern: /beitragsplan/i, instead: 'Sammlung, Teilnahmebeitrag, or Beiträge'},
    {pattern: /wiederkehrende[nrs]? beitr/i, instead: 'Mitgliedsbeitrag'},
    {pattern: /(?<!veranlagungs)zeitr[aä]um/i, instead: 'Jahr'},
    {pattern: /meine finanzen/i, instead: 'Übersicht'},
]

/** The locale files of the app with the key prefixes of their finance texts. */
const LOCALE_FILES = [
    {
        file: join(SRC, 'i18n', 'de-DE.ts'),
        prefixes: ['finance.', 'pages.finance-', 'sidebar.finance', 'permissions.FINANCE_', 'notification.finance'],
    },
    {file: join(SRC, 'i18n', 'de-DE.helpcenter.ts'), prefixes: ['finance']},
    {file: join(SRC, 'i18n', 'refusals', 'finance.ts'), prefixes: ['']},
]

const BACKEND_NOTIFICATIONS = new URL('../../src/main/resources/i18n/notifications_de.json', import.meta.url).pathname

const KEY = /^\s*(?:'([^']+)'|"([^"]+)"|([A-Za-z0-9_$-]+))\s*:\s*(.*)$/
const OPENING = /^\s*export default \{\s*$/
const CLOSING = /^\s*\}/

/**
 * Every text of a locale file with its key path and the line it starts on. A value running over several lines, as a
 * string joined with `+`, belongs to the key above it. A file whose braces the reading cannot follow, closing more than
 * it opened or leaving some open, fails the lint, since its key paths would be wrong.
 */
function textsOf(file) {
    const lines = readFileSync(file, 'utf-8').split('\n')
    const stack = []
    const texts = []
    let current = null
    let broken = false
    lines.forEach((line, index) => {
        if (OPENING.test(line)) {
            stack.push(null)
            current = null
            return
        }
        if (CLOSING.test(line)) {
            if (stack.length === 0) {
                reporter.error(file, index + 1, 'A brace closes more than was opened; the key paths cannot be read.')
                broken = true
                return
            }
            stack.pop()
            current = null
            return
        }
        const key = KEY.exec(line)
        if (key) {
            const name = key[1] ?? key[2] ?? key[3]
            const rest = key[4]
            if (rest.startsWith('{') && !rest.includes('}')) {
                stack.push(name)
                current = null
                return
            }
            current = {path: [...stack.filter(part => part !== null), name].join('.'), line: index + 1, text: rest}
            texts.push(current)
            return
        }
        if (current && /^\s*\+?\s*['"`]/.test(line)) current.text += line
    })
    if (stack.length > 0 && !broken) {
        reporter.error(file, lines.length, `${stack.length} brace(s) stay open at the end; the key paths cannot be read.`)
    }
    return texts
}

/** Every text of the backend's notification texts whose key names the finances, with its key path. */
function backendTexts() {
    const content = readFileSync(BACKEND_NOTIFICATIONS, 'utf-8')
    const lines = content.split('\n')
    const texts = []
    const walk = (node, path) => {
        if (typeof node === 'string') {
            if (!/finance/i.test(path)) return
            const line = lines.findIndex(entry => entry.includes(JSON.stringify(node).slice(1, -1)))
            texts.push({path, line: line + 1, text: node})
            return
        }
        for (const [key, value] of Object.entries(node)) walk(value, path ? `${path}.${key}` : key)
    }
    walk(JSON.parse(content), '')
    return texts
}

function check(file, texts) {
    for (const {path, line, text} of texts) {
        for (const {pattern, instead} of FORBIDDEN) {
            const found = pattern.exec(text)
            if (found) reporter.error(file, line, `${path} carries "${found[0]}". Write ${instead} instead.`)
        }
    }
}

let checked = 0
for (const {file, prefixes} of LOCALE_FILES) {
    const texts = textsOf(file).filter(entry => prefixes.some(prefix => entry.path.startsWith(prefix)))
    check(file, texts)
    checked += texts.length
}
const backend = backendTexts()
check(BACKEND_NOTIFICATIONS, backend)
checked += backend.length

if (reporter.errors.length === 0 && reporter.warnings.length === 0) {
    console.log(`\n${GREEN}${BOLD}Finance wording lint passed.${RESET} ${checked} finance texts checked.\n`)
} else {
    reporter.print()
    reporter.exit()
}
