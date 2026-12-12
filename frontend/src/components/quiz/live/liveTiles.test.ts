/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {liveTiles} from './liveTiles'

const WORDS: [string, string] = ['Wahr', 'Falsch']

/** The tiles follow the order shown, carry letters in that order and know what is right where the solution is sent. */
describe('liveTiles', () => {
    it('lays out multiple choice answers in the order shown', () => {
        const config = {options: [{text: 'A', correct: true}, {text: 'B', correct: false}, {text: 'C', correct: false}]}

        const tiles = liveTiles(QuizQuestionType.MULTIPLE_CHOICE, config, [2, 0, 1], WORDS)

        expect(tiles.map(tile => [tile.place, tile.letter, tile.label, tile.correct])).toEqual([
            [2, 'A', 'C', false], [0, 'B', 'A', true], [1, 'C', 'B', false],
        ])
    })

    it('knows nothing of the solution where the config carries none, and falls back to the own order', () => {
        const tiles = liveTiles(QuizQuestionType.MULTIPLE_CHOICE, {options: [{text: 'A'}, {text: 'B'}]}, [], WORDS)

        expect(tiles.map(tile => [tile.place, tile.correct])).toEqual([[0, null], [1, null]])
    })

    it('puts true before false and marks the right one', () => {
        expect(liveTiles(QuizQuestionType.TRUE_FALSE, {correctAnswer: false}, [], WORDS).map(tile => [tile.label, tile.correct]))
            .toEqual([['Wahr', false], ['Falsch', true]])
        expect(liveTiles(QuizQuestionType.TRUE_FALSE, {}, [], WORDS).map(tile => tile.correct)).toEqual([null, null])
    })

    it('keeps the order of the question where the order shown does not name every answer once', () => {
        const config = {options: [{text: 'A'}, {text: 'B'}]}

        expect(liveTiles(QuizQuestionType.MULTIPLE_CHOICE, config, [1, 1], WORDS).map(tile => tile.place)).toEqual([0, 1])
        expect(liveTiles(QuizQuestionType.MULTIPLE_CHOICE, config, [0, 5], WORDS).map(tile => tile.place)).toEqual([0, 1])
    })

    it('has no tiles for other types', () => {
        expect(liveTiles(QuizQuestionType.ORDERING, {items: ['a']}, [0], WORDS)).toEqual([])
    })
})
