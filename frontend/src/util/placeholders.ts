/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {DocumentLanguage} from '@/api/generated/schema'

/** The longest format after the bar of a key that is still read as one, as the server reads keys. */
const FORMAT_READ_LENGTH = 80

/** Matches `{{ name }}` with optional surrounding whitespace, mirroring the backend pattern. */
const PLACEHOLDER = /\{\{\s*([A-Za-z0-9_.-]+)\s*}}/g

/** What stands between the key of a value and its format, as in `member.birthDate|long`. */
export const FORMAT_SEPARATOR = '|'

/** A key as a template writes it: the key of a value, and for a date the format after a bar. */
export interface PlaceholderKey {
    base: string
    format: string | null
}

/**
 * @param written a key as a template writes it
 * @returns the key read into the key of its value and its format
 */
export function parsePlaceholderKey(written: string): PlaceholderKey {
    const bar = written.indexOf(FORMAT_SEPARATOR)
    if (bar < 0) return {base: written, format: null}
    return {base: written.slice(0, bar), format: written.slice(bar + 1)}
}

/**
 * @param base   the key of a value
 * @param format its format, or null for none
 * @returns the key as a template writes it
 */
export function writtenPlaceholderKey(base: string, format: string | null): string {
    return format === null ? base : `${base}${FORMAT_SEPARATOR}${format}`
}

/** The functions whose arguments are formulas: a text picked by a condition, and the condition of a check. */
export type FormulaFunctionName = 'if' | 'check'

/**
 * What one placeholder of a document template stands for: a key, a function of keys, a function of formulas
 * (`source` is what stands between its parentheses, as the server writes it), or text written like a function
 * that the server refuses.
 */
export type PlaceholderExpression =
    | {kind: 'key', written: string}
    | {kind: 'coalesce', keys: string[]}
    | {kind: 'join', separator: string, keys: string[]}
    | {kind: 'formula', name: FormulaFunctionName, source: string, keys: string[]}
    | {kind: 'malformed', raw: string}

/** One placeholder where it stands in a text. */
export interface FoundPlaceholder {
    start: number
    end: number
    expression: PlaceholderExpression
}

const KEY_AT = new RegExp(
    String.raw`\{\{\s*([A-Za-z0-9_.]+)\s*(?:\|([^{}|"\\\r\n]{0,${FORMAT_READ_LENGTH}}))?}}`, 'y')
const CALL_AT = /\{\{\s*([A-Za-z_][A-Za-z0-9_]*)\s*\(/y
const ARGUMENT_KEY_AT = new RegExp(String.raw`([A-Za-z0-9_.]+)\s*(?:\|([^{}|"\\\r\n,()]{0,${FORMAT_READ_LENGTH}}))?`, 'y')
const SPACE_AT = /\s*/y

/** The longest function read, as the server reads them. */
const FUNCTION_READ_LENGTH = 2000

interface Argument {
    text: string
    quoted: boolean
}

/** Where the parenthesis closing the one just before `from` stands, outside quotes, or -1 where there is none. */
function closingParenthesis(text: string, from: number): number {
    let depth = 1
    let quoted = false
    for (let at = from; at < text.length; at++) {
        const char = text[at]
        if (quoted) {
            if (char === '\\') at++
            else if (char === '"') quoted = false
        } else if (char === '"') {
            quoted = true
        } else if (char === '(') {
            depth++
        } else if (char === ')' && --depth === 0) {
            return at
        }
    }
    return -1
}

/**
 * @param inner an argument list, without its parentheses
 * @returns its parts between its own commas, those in quotes and parentheses left whole, each as written
 */
export function topLevelParts(inner: string): string[] {
    const parts: string[] = []
    let from = 0
    let depth = 0
    let quoted = false
    for (let at = 0; at < inner.length; at++) {
        const char = inner[at]
        if (quoted) {
            if (char === '\\') at++
            else if (char === '"') quoted = false
        } else if (char === '"') quoted = true
        else if (char === '(') depth++
        else if (char === ')') depth--
        else if (char === ',' && depth === 0) {
            parts.push(inner.slice(from, at))
            from = at + 1
        }
    }
    parts.push(inner.slice(from))
    return parts
}

/**
 * Reads `if(...)` or `check(...)` up to its closing parenthesis and braces, or null where it is malformed. Only
 * its shape is checked here, an `if` of two or three parts; the server judges whether each part reads as a
 * formula.
 */
function readFormulaCall(text: string, from: number, name: FormulaFunctionName): {end: number, expression: PlaceholderExpression} | null {
    const close = closingParenthesis(text, from)
    if (close < 0) return null
    let at = close + 1
    while (at < text.length && /\s/.test(text[at]!)) at++
    if (!text.startsWith('}}', at)) return null
    const inner = text.slice(from, close)
    if (inner.trim() === '') return null
    if (name === 'if' && ![2, 3].includes(topLevelParts(inner).length)) return null
    return {
        end: at + 2,
        expression: {kind: 'formula', name, source: name === 'if' ? inner.trim() : inner, keys: formulaKeys(inner)},
    }
}

/** Reads the arguments of a function and its closing braces, or null where they are malformed. */
function readCall(text: string, from: number, name: string): {end: number, expression: PlaceholderExpression} | null {
    if (name === 'if' || name === 'check') return readFormulaCall(text, from, name)
    let at = from
    const skipSpace = () => {
        SPACE_AT.lastIndex = at
        SPACE_AT.exec(text)
        at = SPACE_AT.lastIndex
    }
    const quoted = (): Argument | null => {
        let out = ''
        at++
        while (at < text.length) {
            const next = text[at++]!
            if (next === '"') return {text: out, quoted: true}
            if (next === '\r' || next === '\n') return null
            if (next !== '\\') {
                out += next
                continue
            }
            const escaped = text[at++]
            if (escaped !== '"' && escaped !== '\\') return null
            out += escaped
        }
        return null
    }
    const argument = (): Argument | null => {
        if (text[at] === '"') return quoted()
        ARGUMENT_KEY_AT.lastIndex = at
        const match = ARGUMENT_KEY_AT.exec(text)
        if (!match) return null
        at = ARGUMENT_KEY_AT.lastIndex
        const format = match[2]
        if (format !== undefined && format.trim() === '') return null
        return {text: writtenPlaceholderKey(match[1]!, format?.trim() ?? null), quoted: false}
    }
    const args: Argument[] = []
    for (;;) {
        skipSpace()
        const read = argument()
        if (!read) return null
        args.push(read)
        skipSpace()
        const next = text[at++]
        if (next === ')') break
        if (next !== ',') return null
    }
    skipSpace()
    if (!text.startsWith('}}', at)) return null
    at += 2
    const expression = functionOf(name, args)
    return expression ? {end: at, expression} : null
}

function functionOf(name: string, args: Argument[]): PlaceholderExpression | null {
    if (name === 'coalesce') {
        if (args.length < 2 || args.some(arg => arg.quoted)) return null
        return {kind: 'coalesce', keys: args.map(arg => arg.text)}
    }
    if (name === 'join') {
        const [separator, ...keys] = args
        if (!separator?.quoted || keys.length < 2 || keys.some(arg => arg.quoted)) return null
        return {kind: 'join', separator: separator.text, keys: keys.map(arg => arg.text)}
    }
    return null
}

/**
 * Every placeholder of a document template text, as the server reads them: `{{key}}`, `{{key|format}}`,
 * `{{coalesce(a, b)}}`, `{{join(" ", a, b)}}` and `{{if(condition, then, otherwise)}}`. Text between double braces that starts like a function
 * but is none is malformed and runs to the next closing braces; any other text between them stays text.
 *
 * @param text a text of a template
 */
export function templatePlaceholders(text: string): FoundPlaceholder[] {
    const found: FoundPlaceholder[] = []
    let from = 0
    for (;;) {
        const start = text.indexOf('{{', from)
        if (start < 0) return found
        KEY_AT.lastIndex = start
        const key = KEY_AT.exec(text)
        if (key) {
            found.push({start, end: KEY_AT.lastIndex, expression: {kind: 'key', written: writtenPlaceholderKey(key[1]!, key[2]?.trim() ?? null)}})
            from = KEY_AT.lastIndex
            continue
        }
        CALL_AT.lastIndex = start
        const call = CALL_AT.exec(text)
        if (!call) {
            from = start + 1
            continue
        }
        const read = readCall(text, CALL_AT.lastIndex, call[1]!)
        if (read && read.end - start <= FUNCTION_READ_LENGTH) {
            found.push({start, end: read.end, expression: read.expression})
            from = read.end
            continue
        }
        const close = text.indexOf('}}', start + 2)
        const end = close < 0 ? text.length : close + 2
        found.push({start, end, expression: {kind: 'malformed', raw: text.slice(start, end)}})
        from = end
    }
}

/**
 * The one spelling of a placeholder, as the server looks it up and as it is written back between the
 * braces: the key, or the function with one space after each comma.
 */
export function placeholderToken(expression: PlaceholderExpression): string {
    switch (expression.kind) {
        case 'key': return expression.written
        case 'coalesce': return `coalesce(${expression.keys.join(', ')})`
        case 'join': return `join("${expression.separator.replace(/\\/g, '\\\\').replace(/"/g, '\\"')}", ${expression.keys.join(', ')})`
        case 'formula': return `${expression.name}(${expression.source})`
        case 'malformed': return expression.raw
    }
}

/** The keys a placeholder reads, a date with its format: one for a key, every argument for a function. */
export function placeholderExpressionKeys(expression: PlaceholderExpression): string[] {
    switch (expression.kind) {
        case 'key': return [expression.written]
        case 'coalesce':
        case 'join':
        case 'formula': return expression.keys
        case 'malformed': return []
    }
}

/**
 * How a function of placeholders is called, from the labels of its keys joined into one text.
 *
 * @property coalesce the words for the first of several values that is there
 * @property join     the words for the values that are there, joined by a separator
 * @property if       the words for a text picked by a condition on these values
 * @property check    the words for the condition of a check on these values
 */
export interface PlaceholderFunctionWords {
    coalesce: (labels: string) => string
    join: (separator: string, labels: string) => string
    if: (labels: string) => string
    check: (labels: string) => string
}

const FUNCTION_WORDS: Record<DocumentLanguage, PlaceholderFunctionWords> = {
    [DocumentLanguage.DE]: {
        coalesce: labels => `erstes von: ${labels}`,
        join: (separator, labels) => `verbunden mit „${separator}“: ${labels}`,
        if: labels => `wenn mit: ${labels}`,
        check: labels => `Bedingung mit: ${labels}`,
    },
    [DocumentLanguage.EN]: {
        coalesce: labels => `first of: ${labels}`,
        join: (separator, labels) => `joined with “${separator}”: ${labels}`,
        if: labels => `if on: ${labels}`,
        check: labels => `condition on: ${labels}`,
    },
}

/**
 * How a function of placeholders is called in a template of the language given, in the words the server
 * uses for it in the list of missing values.
 *
 * @param language the language the template prints in
 */
export function placeholderFunctionWords(language: DocumentLanguage): PlaceholderFunctionWords {
    return FUNCTION_WORDS[language]
}

/**
 * @param text a text of a template
 * @returns every key it reads, the arguments of its functions among them, each once in the order they first appear
 */
export function templateKeys(text: string): string[] {
    return [...new Set(templatePlaceholders(text).flatMap(found => placeholderExpressionKeys(found.expression)))]
}

/** A key as a formula writes it: bare, starting with a letter, with its format after a bar where it has one. */
const FORMULA_KEY = /[A-Za-z][A-Za-z0-9_.]*(?:\|[^\s{}|"\\,()=!<>&?:+*/]+)?/y

/**
 * The keys a formula of a template reads, such as the condition of a check field. Texts in quotes and the
 * names of functions are left out, and so are `true` and `false`, the way the server reads a formula.
 *
 * @param formula a formula with bare keys, such as `profile.16 != "weiblich" && !empty(member.email)`
 * @returns every key it reads, each once in the order they first appear
 */
export function formulaKeys(formula: string): string[] {
    return [...new Set(formulaKeySpans(formula).map(span => span.key))]
}

/** Where a key stands in a formula. */
export interface FormulaKeySpan {
    start: number
    end: number
    key: string
}

/**
 * @param formula a formula with bare keys
 * @returns every key it reads where it stands, in order, a key written twice listed twice; texts in quotes,
 *     function names, `true` and `false` left out as in {@link formulaKeys}
 */
export function formulaKeySpans(formula: string): FormulaKeySpan[] {
    const spans: FormulaKeySpan[] = []
    let at = 0
    while (at < formula.length) {
        const char = formula[at]!
        if (char === '"') {
            at = afterQuoted(formula, at)
            continue
        }
        FORMULA_KEY.lastIndex = at
        const found = /[A-Za-z]/.test(char) ? FORMULA_KEY.exec(formula) : null
        if (!found) {
            at++
            continue
        }
        const word = found[0]
        const end = at + word.length
        if (formula[end] !== '(' && !/^(true|false)$/i.test(word)) spans.push({start: at, end, key: word})
        at = end
    }
    return spans
}

/** Where a text in quotes that starts at `start` ends, its escapes skipped, or the end of the formula. */
function afterQuoted(formula: string, start: number): number {
    for (let at = start + 1; at < formula.length; at++) {
        if (formula[at] === '\\') at++
        else if (formula[at] === '"') return at + 1
    }
    return formula.length
}

/**
 * @param token the token of a placeholder, as {@link placeholderToken} spells it
 * @returns the placeholder it spells: a function where it reads as one, a key otherwise
 */
export function placeholderOfToken(token: string): PlaceholderExpression {
    const [only, ...rest] = templatePlaceholders(`{{${token}}}`)
    return only && rest.length === 0 && only.expression.kind !== 'key' && only.expression.kind !== 'malformed'
        ? only.expression
        : {kind: 'key', written: token}
}

/**
 * Replaces every placeholder of a document template text, keys and functions alike; text written like a
 * function that the server refuses stays as it is.
 *
 * @param text        the text with `{{key}}`, `{{key|format}}` and functions in it
 * @param replacement what a placeholder becomes, given its token (the key with the format trimmed, or the
 *                    function as {@link placeholderToken} spells it)
 */
export function replaceTemplatePlaceholders(text: string,
    replacement: (token: string, expression: PlaceholderExpression) => string): string {
    let out = ''
    let at = 0
    for (const {start, end, expression} of templatePlaceholders(text)) {
        out += text.slice(at, start)
        out += expression.kind === 'malformed' ? expression.raw : replacement(placeholderToken(expression), expression)
        at = end
    }
    return out + text.slice(at)
}

/** A run of plain text, or one placeholder with its token and the text it was written as. */
export type TemplateTextSegment =
    | {kind: 'text', text: string}
    | {kind: 'placeholder', token: string, raw: string}

/**
 * A document template text cut into plain text and placeholders, in order, so that the raw text of the
 * pieces put together is the text again. Text written like a function that the server refuses stays text.
 *
 * @param text a text of a template
 */
export function templateTextSegments(text: string): TemplateTextSegment[] {
    const segments: TemplateTextSegment[] = []
    const addText = (piece: string) => {
        if (piece === '') return
        const last = segments.at(-1)
        if (last?.kind === 'text') last.text += piece
        else segments.push({kind: 'text', text: piece})
    }
    let at = 0
    for (const {start, end, expression} of templatePlaceholders(text)) {
        addText(text.slice(at, start))
        if (expression.kind === 'malformed') addText(expression.raw)
        else segments.push({kind: 'placeholder', token: placeholderToken(expression), raw: text.slice(start, end)})
        at = end
    }
    addText(text.slice(at))
    return segments
}

/**
 * Replaces every placeholder that has a value, leaving the ones without a value standing so a
 * missing value stays visible. Used for the editor preview; the published document is rendered
 * by the backend.
 */
export function applyPlaceholders(text: string, values: Record<string, string>): string {
    if (!text.includes('{{')) return text
    return text.replace(PLACEHOLDER, (token, name: string) => values[name] || token)
}

/** Returns every placeholder name appearing in the given text. */
export function placeholderNames(text: string): string[] {
    return [...new Set([...text.matchAll(PLACEHOLDER)].map(match => match[1] as string))]
}
