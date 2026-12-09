/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType, type GenerationShape} from '@/api/generated/schema'
import {getItem, setItem} from '@/api/storage'

/** A part held as a range from its lowest to its highest number. */
export type RangePart = 'right' | 'wrong' | 'samples' | 'expected' | 'accepted' | 'sentences' | 'gaps' | 'pairs' | 'distractors' | 'steps'

/** A part held as a yes or no. */
export type TogglePart = 'ordered' | 'wrongWords'

/** One field of a type's parts: a range with its limits, or a switch. A range may show only while a switch is on. */
export type ShapeField =
    | {kind: 'range'; part: RangePart; lowest: number; highest: number; shownWith?: TogglePart}
    | {kind: 'toggle'; part: TogglePart}

/** Every type an AI can write, which the server accepts for generation; the picture types are left out. */
export const AI_WRITTEN_TYPES: readonly QuizQuestionType[] = [
    QuizQuestionType.MULTIPLE_CHOICE,
    QuizQuestionType.TRUE_FALSE,
    QuizQuestionType.FREE_ANSWER,
    QuizQuestionType.ENUMERATION,
    QuizQuestionType.FILL_IN_THE_BLANK,
    QuizQuestionType.CONNECT,
    QuizQuestionType.ORDERING,
]

/**
 * The parts an AI builds a question of per type, as the generation page and the regenerate dialog offer them. The
 * limits are the server's; the server checks them again and refuses what does not fit.
 */
const FIELDS: Readonly<Partial<Record<QuizQuestionType, readonly ShapeField[]>>> = {
    [QuizQuestionType.MULTIPLE_CHOICE]: [
        {kind: 'range', part: 'right', lowest: 1, highest: 4},
        {kind: 'range', part: 'wrong', lowest: 2, highest: 8},
    ],
    [QuizQuestionType.FREE_ANSWER]: [{kind: 'range', part: 'samples', lowest: 1, highest: 10}],
    [QuizQuestionType.ENUMERATION]: [
        {kind: 'range', part: 'expected', lowest: 1, highest: 30},
        {kind: 'range', part: 'accepted', lowest: 1, highest: 30},
        {kind: 'toggle', part: 'ordered'},
    ],
    [QuizQuestionType.FILL_IN_THE_BLANK]: [
        {kind: 'range', part: 'sentences', lowest: 1, highest: 10},
        {kind: 'range', part: 'gaps', lowest: 1, highest: 5},
        {kind: 'toggle', part: 'wrongWords'},
        {kind: 'range', part: 'wrong', lowest: 1, highest: 10, shownWith: 'wrongWords'},
    ],
    [QuizQuestionType.CONNECT]: [
        {kind: 'range', part: 'pairs', lowest: 2, highest: 12},
        {kind: 'range', part: 'distractors', lowest: 0, highest: 6},
    ],
    [QuizQuestionType.ORDERING]: [{kind: 'range', part: 'steps', lowest: 2, highest: 12}],
}

const DEFAULTS: Readonly<Partial<Record<QuizQuestionType, GenerationShape>>> = {
    [QuizQuestionType.MULTIPLE_CHOICE]: {right: {min: 1, max: 4}, wrong: {min: 2, max: 3}},
    [QuizQuestionType.FREE_ANSWER]: {samples: {min: 1, max: 3}},
    [QuizQuestionType.ENUMERATION]: {expected: {min: 3, max: 3}, accepted: {min: 3, max: 10}, ordered: false},
    [QuizQuestionType.FILL_IN_THE_BLANK]: {sentences: {min: 1, max: 5}, gaps: {min: 1, max: 2}, wrongWords: true, wrong: {min: 2, max: 4}},
    [QuizQuestionType.CONNECT]: {pairs: {min: 3, max: 5}, distractors: {min: 1, max: 3}},
    [QuizQuestionType.ORDERING]: {steps: {min: 3, max: 5}},
}

/** The browser key holding the parts last chosen per type, for every catalog. */
export const SHAPES_STORAGE_KEY = 'quizGeneration.shapes'

/** The fields a type offers, none for a type without parts. */
export function shapeFieldsOf(type: QuizQuestionType): readonly ShapeField[] {
    return FIELDS[type] ?? []
}

/** The parts a type is written with when nobody chose them, as a fresh copy. */
export function defaultShapeOf(type: QuizQuestionType): GenerationShape {
    return JSON.parse(JSON.stringify(DEFAULTS[type] ?? {})) as GenerationShape
}

function storedShapes(): Partial<Record<QuizQuestionType, GenerationShape>> {
    try {
        const raw = getItem(SHAPES_STORAGE_KEY)
        const parsed: unknown = raw ? JSON.parse(raw) : null
        return parsed && typeof parsed === 'object' ? parsed as Partial<Record<QuizQuestionType, GenerationShape>> : {}
    } catch {
        return {}
    }
}

/** The parts last chosen for a type in this browser, over the defaults; the defaults when none were kept. */
export function rememberedShapeOf(type: QuizQuestionType): GenerationShape {
    return {...defaultShapeOf(type), ...(storedShapes()[type] ?? {})}
}

/** Keeps the parts chosen for a type in this browser for the next run. */
export function rememberShape(type: QuizQuestionType, shape: GenerationShape): void {
    try {
        setItem(SHAPES_STORAGE_KEY, JSON.stringify({...storedShapes(), [type]: shape}))
    } catch {
        void 0
    }
}

/**
 * Whether the parts can be sent as they are: every range shown turned the right way and inside its limits, and an
 * enumeration accepting at least as many answers as it expects. The server checks the same and refuses otherwise.
 */
export function shapeFits(type: QuizQuestionType, shape: GenerationShape): boolean {
    const rangesFit = shapeFieldsOf(type).every(field => {
        if (field.kind !== 'range') return true
        if (field.shownWith && !shape[field.shownWith]) return true
        const range = shape[field.part]
        return !!range && range.min !== undefined && range.max !== undefined
            && range.min <= range.max && range.min >= field.lowest && range.max <= field.highest
    })
    if (!rangesFit) return false
    if (type !== QuizQuestionType.ENUMERATION) return true
    const {expected, accepted} = shape
    return (accepted?.min ?? 0) >= (expected?.min ?? 0) && (accepted?.max ?? 0) >= (expected?.max ?? 0)
}
