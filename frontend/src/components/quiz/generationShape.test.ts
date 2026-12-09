/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {AI_WRITTEN_TYPES} from './aiWrittenTypes'
import {SHAPES_STORAGE_KEY, defaultShapeOf, rememberShape, rememberedShapeOf, shapeFits} from './generationShape'

const stored = vi.hoisted(() => new Map<string, string>())
vi.mock('@/api/storage', () => ({
    getItem: (key: string) => stored.get(key) ?? null,
    setItem: (key: string, value: string) => stored.set(key, value),
}))

const PICTURE_TYPES: readonly QuizQuestionType[] = [QuizQuestionType.IMAGE_TEXT, QuizQuestionType.IMAGE_LABEL, QuizQuestionType.IMAGE_MATCH]

describe('generationShape', () => {
    beforeEach(() => stored.clear())

    it('offers every type but the picture types', () => {
        expect([...AI_WRITTEN_TYPES].sort()).toEqual(Object.values(QuizQuestionType).filter(type => !PICTURE_TYPES.includes(type)).sort())
    })

    it('starts every type from defaults that fit', () => {
        for (const type of AI_WRITTEN_TYPES) expect(shapeFits(type, defaultShapeOf(type)), type).toBe(true)
    })

    it('refuses a range turned round, one beyond its limits, and an enumeration accepting fewer than it expects', () => {
        expect(shapeFits(QuizQuestionType.MULTIPLE_CHOICE, {right: {min: 3, max: 2}, wrong: {min: 2, max: 3}})).toBe(false)
        expect(shapeFits(QuizQuestionType.MULTIPLE_CHOICE, {right: {min: 1, max: 5}, wrong: {min: 2, max: 3}})).toBe(false)
        expect(shapeFits(QuizQuestionType.ENUMERATION, {expected: {min: 3, max: 5}, accepted: {min: 3, max: 4}})).toBe(false)
        expect(shapeFits(QuizQuestionType.FILL_IN_THE_BLANK, {sentences: {min: 1, max: 2}, gaps: {min: 1, max: 2}, wrongWords: false, wrong: {min: 0, max: 99}})).toBe(true)
    })

    it('remembers the parts per type and falls back to the defaults when the stored value is unreadable', () => {
        rememberShape(QuizQuestionType.ORDERING, {steps: {min: 4, max: 6}})
        expect(rememberedShapeOf(QuizQuestionType.ORDERING)).toEqual({steps: {min: 4, max: 6}})
        expect(rememberedShapeOf(QuizQuestionType.CONNECT)).toEqual(defaultShapeOf(QuizQuestionType.CONNECT))

        stored.set(SHAPES_STORAGE_KEY, '{broken')
        expect(rememberedShapeOf(QuizQuestionType.ORDERING)).toEqual(defaultShapeOf(QuizQuestionType.ORDERING))
    })
})
