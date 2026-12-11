/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {FORMULA_FUNCTIONS, quotedFormulaText, type FormulaCompletion, type FormulaFunctionName, type FormulaSyntax} from '@/util/formula'

/**
 * A value a formula can refer to: a field of a waiting list, a placeholder of a template.
 *
 * @property name   how the formula writes it: the label in brackets for a waiting list, the key in a template
 * @property label  what a person knows it by
 * @property hint   what kind of value it is, shown beside it
 * @property values the answers it can have, such as those of a choice or a gender question, offered after `==`
 */
export interface FormulaReference {
    name: string
    label: string
    hint?: string
    values?: readonly string[]
}

/**
 * One entry offered while a formula is typed.
 *
 * @property shown     what the list shows
 * @property hint      what kind of entry it is
 * @property insert    what replaces the typed part, from `start` to the cursor
 * @property start     where the replaced part starts
 * @property reference the reference it stands for, which an editor with chips puts in as a chip instead
 */
export interface FormulaSuggestion {
    shown: string
    hint: string
    insert: string
    start: number
    reference?: string
}

/**
 * The words of the entries in the editor's language: the hints, and how each function is written out with
 * words for its arguments.
 */
export interface FormulaSuggestionWords {
    function: string
    answer: string
    signature: (name: FormulaFunctionName) => string
}

const MAX_SUGGESTIONS = 30

function matches(partial: string, ...candidates: string[]): boolean {
    const term = partial.toLowerCase()
    return candidates.some(candidate => candidate.toLowerCase().includes(term))
}

/**
 * @param completion what the cursor is in the middle of ({@link formulaCompletion})
 * @param references the values the formula can refer to
 * @param syntax     how the formula writes references
 * @param words      the hints in the editor's language
 * @returns what to offer, references and functions for a word, the answers of a reference for a value
 */
export function formulaSuggestions(
    completion: FormulaCompletion,
    references: readonly FormulaReference[],
    syntax: FormulaSyntax,
    words: FormulaSuggestionWords,
): FormulaSuggestion[] {
    if (completion.kind === 'none') return []
    if (completion.kind === 'value') {
        const reference = references.find(candidate => candidate.name === completion.reference)
        return (reference?.values ?? [])
            .filter(value => matches(completion.partial, value))
            .map(value => ({shown: value, hint: words.answer, insert: quotedFormulaText(value), start: completion.start}))
            .slice(0, MAX_SUGGESTIONS)
    }
    const offersFields = syntax === 'keys' || completion.opened
    const offersFunctions = syntax === 'keys' || !completion.opened
    const fields = !offersFields ? [] : references
        .filter(reference => matches(completion.partial, reference.label, reference.name))
        .map(reference => ({
            shown: syntax === 'bracketed' ? `[${reference.name}]` : reference.label,
            hint: reference.hint ?? '',
            insert: syntax === 'bracketed' ? `[${reference.name}]` : reference.name,
            start: completion.start,
            reference: reference.name,
        }))
    const functions = !offersFunctions ? [] : FORMULA_FUNCTIONS
        .filter(function_ => function_.name.startsWith(completion.partial.toLowerCase()))
        .map(function_ => ({shown: words.signature(function_.name), hint: words.function, insert: `${function_.name}(`, start: completion.start}))
    return [...fields, ...functions].slice(0, MAX_SUGGESTIONS)
}
