/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/**
 * Formulas as the server reads them, for the editors that write them: whether a formula has the right shape,
 * where it does not, and what to offer at the cursor. The server stays the one that evaluates a formula and
 * refuses one it cannot read; this reads only the shape, so a mistake is marked while it is typed.
 *
 * <p>The grammar is the server's: `? :`, `||`, `&&`, `!`, the comparisons, `+ -`, `* /`, a leading `-`,
 * numbers, texts in double quotes, `true`, `false`, functions and references. How a reference is written
 * depends on where the formula stands ({@link FormulaSyntax}).
 */

/** How a formula writes a reference to a value: a field label in brackets, or a template key bare. */
export type FormulaSyntax = 'bracketed' | 'keys'

/** Why a formula cannot be read, the same reasons the server knows. */
export type FormulaError =
    | 'UNEXPECTED_CHARACTER'
    | 'UNCLOSED_TEXT'
    | 'UNCLOSED_REFERENCE'
    | 'UNKNOWN_NAME'
    | 'UNKNOWN_FUNCTION'
    | 'ARGUMENT_COUNT'
    | 'UNEXPECTED_TOKEN'
    | 'UNEXPECTED_END'
    | 'UNCLOSED_PARENTHESIS'
    | 'TOO_DEEP'

/** Where and why a formula cannot be read. */
export interface FormulaProblem {
    error: FormulaError
    position: number
}

/** The functions a formula knows, in the order they are offered. */
export type FormulaFunctionName = 'if' | 'in' | 'empty' | 'coalesce' | 'join' | 'concat' | 'age'

/** A function a formula may call, with the fewest and the most arguments it takes. */
export interface FormulaFunctionInfo {
    name: FormulaFunctionName
    min: number
    max: number
}

/** Every function a formula knows, in the order they are offered. */
export const FORMULA_FUNCTIONS: readonly FormulaFunctionInfo[] = [
    {name: 'if', min: 2, max: 3},
    {name: 'in', min: 2, max: Infinity},
    {name: 'empty', min: 1, max: 1},
    {name: 'coalesce', min: 1, max: Infinity},
    {name: 'join', min: 2, max: Infinity},
    {name: 'concat', min: 1, max: Infinity},
    {name: 'age', min: 1, max: 2},
]

const MAX_DEPTH = 100
const TWO_CHARACTER_SYMBOLS = ['==', '!=', '<=', '>=', '&&', '||']
const ONE_CHARACTER_SYMBOLS = '+-*/<>!?:(),'
const COMPARISONS = ['==', '!=', '<', '>', '<=', '>=']
const KEY = /[A-Za-z][A-Za-z0-9_.]*(?:\|[^\s{}|"\\,()=!<>&?:+*/]+)?/y
const WORD = /[A-Za-z][A-Za-z0-9_]*/y
const BLANK = /[^\S\u00A0\u2007\u202F]/

type Token =
    | {kind: 'number' | 'text' | 'bool', position: number}
    | {kind: 'reference', name: string, position: number}
    | {kind: 'function', name: string, position: number}
    | {kind: 'symbol', symbol: string, position: number}
    | {kind: 'end', position: number}

class Problem extends Error {
    constructor(readonly problem: FormulaProblem) {
        super(problem.error)
    }
}

function fail(error: FormulaError, position: number): never {
    throw new Problem({error, position})
}

/** How long the reference starting at `at` is in the syntax given, or 0 where none starts there. */
function referenceLength(formula: string, at: number, syntax: FormulaSyntax): number {
    if (syntax === 'bracketed') {
        if (formula[at] !== '[') return 0
        const end = formula.indexOf(']', at + 1)
        return end < 0 ? 0 : end - at + 1
    }
    KEY.lastIndex = at
    return KEY.exec(formula)?.[0].length ?? 0
}

function referenceName(written: string, syntax: FormulaSyntax): string {
    return syntax === 'bracketed' ? written.slice(1, -1) : written
}

function wordAt(formula: string, at: number): string | null {
    WORD.lastIndex = at
    return WORD.exec(formula)?.[0] ?? null
}

function isTruthWord(word: string): boolean {
    return /^(true|false)$/i.test(word)
}

/** Where a text in quotes starting at `start` ends, or -1 where it is not closed. */
function textEnd(formula: string, start: number): number {
    for (let at = start + 1; at < formula.length; at++) {
        if (formula[at] === '\\') at++
        else if (formula[at] === '"') return at + 1
    }
    return -1
}

function tokens(formula: string, syntax: FormulaSyntax): Token[] {
    const out: Token[] = []
    let at = 0
    while (at < formula.length) {
        const char = formula[at]!
        if (BLANK.test(char)) {
            at++
            continue
        }
        if (char === '"') {
            const end = textEnd(formula, at)
            if (end < 0) fail('UNCLOSED_TEXT', at)
            out.push({kind: 'text', position: at})
            at = end
            continue
        }
        if (/\d/.test(char) || (char === '.' && /\d/.test(formula[at + 1] ?? ''))) {
            const match = /\d*(?:\.\d+)?/y
            match.lastIndex = at
            const length = Math.max(match.exec(formula)?.[0].length ?? 1, 1)
            if (!Number.isFinite(Number(formula.slice(at, at + length)))) fail('UNEXPECTED_TOKEN', at)
            out.push({kind: 'number', position: at})
            at += length
            continue
        }
        const word = wordAt(formula, at)
        if (word && formula[at + word.length] === '(') {
            out.push({kind: 'function', name: word.toLowerCase(), position: at})
            at += word.length
            continue
        }
        const length = referenceLength(formula, at, syntax)
        if (length > 0 && !(word && length === word.length && isTruthWord(word))) {
            out.push({kind: 'reference', name: referenceName(formula.slice(at, at + length), syntax), position: at})
            at += length
            continue
        }
        if (syntax === 'bracketed' && char === '[') fail('UNCLOSED_REFERENCE', at)
        if (word) {
            if (!isTruthWord(word)) fail('UNKNOWN_NAME', at)
            out.push({kind: 'bool', position: at})
            at += word.length
            continue
        }
        const two = formula.slice(at, at + 2)
        if (TWO_CHARACTER_SYMBOLS.includes(two)) {
            out.push({kind: 'symbol', symbol: two, position: at})
            at += 2
            continue
        }
        if (!ONE_CHARACTER_SYMBOLS.includes(char)) fail('UNEXPECTED_CHARACTER', at)
        out.push({kind: 'symbol', symbol: char, position: at})
        at++
    }
    out.push({kind: 'end', position: formula.length})
    return out
}

/** Reads tokens into nothing but their shape, from the loosest binding to the tightest, as the server does. */
class Shape {
    private index = 0
    private depth = 0

    constructor(private readonly list: Token[]) {}

    read() {
        this.conditional()
        if (this.peek().kind !== 'end') this.unexpected()
    }

    private peek(): Token {
        return this.list[this.index]!
    }

    private accept(symbol: string): boolean {
        const token = this.peek()
        if (token.kind === 'symbol' && token.symbol === symbol) {
            this.index++
            return true
        }
        return false
    }

    private nested(read: () => void) {
        if (++this.depth > MAX_DEPTH) fail('TOO_DEEP', this.peek().position)
        read()
        this.depth--
    }

    private unexpected(): never {
        const token = this.peek()
        return fail(token.kind === 'end' ? 'UNEXPECTED_END' : 'UNEXPECTED_TOKEN', token.position)
    }

    private conditional() {
        this.nested(() => {
            this.binary(['||'], () => this.binary(['&&'], () => this.not()))
            if (!this.accept('?')) return
            this.conditional()
            if (!this.accept(':')) this.unexpected()
            this.conditional()
        })
    }

    private binary(symbols: string[], operand: () => void) {
        operand()
        for (;;) {
            const token = this.peek()
            if (token.kind !== 'symbol' || !symbols.includes(token.symbol)) return
            this.index++
            operand()
        }
    }

    private not() {
        if (this.accept('!')) return this.nested(() => this.not())
        this.binary(COMPARISONS, () => this.binary(['+', '-'], () => this.binary(['*', '/'], () => this.unary())))
    }

    private unary() {
        if (this.accept('-')) return this.nested(() => this.unary())
        this.primary()
    }

    private primary() {
        const token = this.peek()
        if (token.kind === 'number' || token.kind === 'text' || token.kind === 'bool' || token.kind === 'reference') {
            this.index++
            return
        }
        if (token.kind === 'function') {
            this.index++
            this.call(token.name, token.position)
            return
        }
        if (token.kind === 'symbol' && token.symbol === '(') {
            this.index++
            this.conditional()
            if (!this.accept(')')) fail('UNCLOSED_PARENTHESIS', token.position)
            return
        }
        this.unexpected()
    }

    private call(name: string, position: number) {
        const known = FORMULA_FUNCTIONS.find(function_ => function_.name === name)
        if (!known) fail('UNKNOWN_FUNCTION', position)
        this.accept('(')
        let count = 0
        if (!this.accept(')')) {
            do {
                this.conditional()
                count++
            } while (this.accept(','))
            if (!this.accept(')')) fail('UNCLOSED_PARENTHESIS', position)
        }
        if (count < known.min || count > known.max) fail('ARGUMENT_COUNT', position)
    }
}

/**
 * @param formula a formula, empty for none
 * @param syntax  how it writes references
 * @returns where and why it cannot be read, or null where its shape is right or it is empty
 */
export function formulaProblem(formula: string, syntax: FormulaSyntax): FormulaProblem | null {
    if (formula.trim() === '') return null
    try {
        new Shape(tokens(formula, syntax)).read()
        return null
    } catch (error) {
        if (error instanceof Problem) return error.problem
        throw error
    }
}

/**
 * What the cursor is in the middle of, so an editor knows what to offer:
 *  - `reference`: a reference or a function name is being written, `partial` is what is typed of it, and
 *    `opened` is set where a bracket is open, which only a reference of the bracketed syntax opens;
 *  - `value`: a value to compare a reference with, after `==`, `!=` or within `in(...)`; `quoted` is set
 *    where its opening quote is typed already;
 *  - `none`: nothing to offer.
 */
export type FormulaCompletion =
    | {kind: 'reference', partial: string, start: number, opened: boolean}
    | {kind: 'value', reference: string, partial: string, start: number, quoted: boolean}
    | {kind: 'none'}

/** The references and symbols up to a position, without failing on what is unfinished. */
function looseTokens(formula: string, syntax: FormulaSyntax): Token[] {
    const out: Token[] = []
    let at = 0
    while (at < formula.length) {
        const char = formula[at]!
        if (char === '"') {
            const end = textEnd(formula, at)
            out.push({kind: 'text', position: at})
            if (end < 0) break
            at = end
            continue
        }
        const word = wordAt(formula, at)
        if (word && formula[at + word.length] === '(') {
            out.push({kind: 'function', name: word.toLowerCase(), position: at})
            at += word.length
            continue
        }
        const length = referenceLength(formula, at, syntax)
        if (length > 0) {
            out.push({kind: 'reference', name: referenceName(formula.slice(at, at + length), syntax), position: at})
            at += length
            continue
        }
        const two = formula.slice(at, at + 2)
        if (TWO_CHARACTER_SYMBOLS.includes(two)) {
            out.push({kind: 'symbol', symbol: two, position: at})
            at += 2
            continue
        }
        if (ONE_CHARACTER_SYMBOLS.includes(char)) out.push({kind: 'symbol', symbol: char, position: at})
        at += word ? word.length : 1
    }
    return out
}

/** The reference a value at the end of these tokens is compared with, or null where it is compared with none. */
function comparedReference(list: Token[]): string | null {
    const last = list.at(-1)
    const before = list.at(-2)
    if (last?.kind === 'symbol' && (last.symbol === '==' || last.symbol === '!=') && before?.kind === 'reference') {
        return before.name
    }
    let depth = 0
    for (let index = list.length - 1; index >= 0; index--) {
        const token = list[index]!
        if (token.kind === 'symbol' && token.symbol === ')') depth++
        if (token.kind === 'symbol' && token.symbol === '(') {
            if (depth === 0) {
                const callee = list[index - 1]
                const first = list[index + 1]
                const sawComma = list.slice(index + 1).some(other => other.kind === 'symbol' && other.symbol === ',')
                return callee?.kind === 'function' && callee.name === 'in' && first?.kind === 'reference' && sawComma
                    && (last?.kind === 'symbol' && last.symbol === ',') ? first.name : null
            }
            depth--
        }
    }
    return null
}

/**
 * @param before the formula up to the cursor
 * @param syntax how it writes references
 * @returns what is being written at the cursor
 */
export function formulaCompletion(before: string, syntax: FormulaSyntax): FormulaCompletion {
    const list = looseTokens(before, syntax)
    const last = list.at(-1)
    if (last?.kind === 'text' && textEnd(before, last.position) < 0) {
        const reference = comparedReference(list.slice(0, -1))
        return reference === null
            ? {kind: 'none'}
            : {kind: 'value', reference, partial: before.slice(last.position + 1), start: last.position, quoted: true}
    }
    if (syntax === 'bracketed') {
        const open = before.lastIndexOf('[')
        if (open >= 0 && !before.slice(open).includes(']') && !insideText(before, open)) {
            return {kind: 'reference', partial: before.slice(open + 1), start: open, opened: true}
        }
    }
    const typed = /[A-Za-z][A-Za-z0-9_.]*$/.exec(before)
    if (typed && !insideText(before, typed.index)) {
        return {kind: 'reference', partial: typed[0], start: typed.index, opened: false}
    }
    const reference = comparedReference(list)
    return reference === null
        ? {kind: 'none'}
        : {kind: 'value', reference, partial: '', start: before.length, quoted: false}
}

function insideText(formula: string, at: number): boolean {
    let open = false
    for (let index = 0; index < at; index++) {
        if (formula[index] === '\\' && open) index++
        else if (formula[index] === '"') open = !open
    }
    return open
}

/**
 * @param value a value to compare with
 * @returns the value as a text in quotes, its quotes and backslashes escaped
 */
export function quotedFormulaText(value: string): string {
    return `"${value.replace(/\\/g, '\\\\').replace(/"/g, '\\"')}"`
}
