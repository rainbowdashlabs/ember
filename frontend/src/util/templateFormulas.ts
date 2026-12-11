/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {quotedFormulaText} from './formula'
import {formulaKeySpans, replaceTemplatePlaceholders, templatePlaceholders, templateTextSegments, topLevelParts} from './placeholders'

/**
 * How the template editor shows formulas as text with chips and writes them back: a condition with its keys as
 * chips, and a text a condition picks as a text with placeholders. What is stored is always the formula the
 * server reads, with bare keys.
 */

/**
 * @param formula a formula with bare keys
 * @returns the same formula with each key written as `{{key}}`, so a text input draws it as a chip
 */
export function formulaAsChipText(formula: string): string {
    let out = formula
    for (const {start, end, key} of formulaKeySpans(formula).reverse()) {
        out = `${out.slice(0, start)}{{${key}}}${out.slice(end)}`
    }
    return out
}

/**
 * @param text a formula as a text input holds it, its keys and functions as `{{...}}`
 * @returns the formula with bare keys, as the server reads it
 */
export function chipTextAsFormula(text: string): string {
    return replaceTemplatePlaceholders(text, token => token)
}

/**
 * A text with placeholders as the formula that prints it: a text in quotes, a single placeholder, or
 * `concat(...)` of the pieces in order.
 *
 * @param text a text with placeholders, such as `Hallo {{member.firstName}}`
 * @returns the formula, `""` for an empty text
 */
export function textAsFormula(text: string): string {
    const parts = templateTextSegments(text)
        .map(segment => segment.kind === 'text' ? quotedFormulaText(segment.text) : segment.token)
    if (parts.length === 0) return '""'
    return parts.length === 1 ? parts[0]! : `concat(${parts.join(', ')})`
}

const QUOTED = /^"((?:[^"\\]|\\.)*)"$/

/** One piece of a formula as text: a text in quotes unquoted, or a placeholder as `{{...}}`, or null. */
function pieceAsText(piece: string): string | null {
    const trimmed = piece.trim()
    const quoted = QUOTED.exec(trimmed)
    if (quoted) return quoted[1]!.replace(/\\(.)/g, '$1')
    const found = templatePlaceholders(`{{${trimmed}}}`)
    if (found.length !== 1) return null
    const expression = found[0]!.expression
    return expression.kind === 'key' || expression.kind === 'coalesce' || expression.kind === 'join'
        ? `{{${trimmed}}}`
        : null
}

/**
 * The reverse of {@link textAsFormula}: a formula that only puts texts and placeholders together, as a text
 * with placeholders.
 *
 * @param formula a formula
 * @returns the text, or null where the formula does more than put texts and placeholders together
 */
export function formulaAsText(formula: string): string | null {
    const trimmed = formula.trim()
    const concat = /^concat\s*\(([\s\S]*)\)$/.exec(trimmed)
    const pieces = concat && topLevelParts(concat[1]!).length > 0 ? topLevelParts(concat[1]!) : [trimmed]
    const texts = pieces.map(pieceAsText)
    return texts.every(text => text !== null) ? texts.join('') : null
}

/** The three parts of an `if`, each a formula as written; `otherwise` is null where it has none. */
export interface IfParts {
    condition: string
    then: string
    otherwise: string | null
}

/**
 * @param source what stands between the parentheses of an `if`
 * @returns its parts, or null where it does not have two or three
 */
export function ifParts(source: string): IfParts | null {
    const parts = topLevelParts(source).map(part => part.trim())
    if (parts.length < 2 || parts.length > 3) return null
    return {condition: parts[0]!, then: parts[1]!, otherwise: parts[2] ?? null}
}

/**
 * @param parts the parts of an `if`
 * @returns its token, as the server writes it and a chip holds it
 */
export function ifToken(parts: IfParts): string {
    const otherwise = parts.otherwise === null ? '' : `, ${parts.otherwise}`
    return `if(${parts.condition}, ${parts.then}${otherwise})`
}
