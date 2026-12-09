/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {missingWrongAnswers} from './wrongAnswerCount'

describe('missingWrongAnswers', () => {
    it('adds the number, fills up all answers or only the wrong ones, and never asks for less than none', () => {
        expect(missingWrongAnswers('add', 2, 4, 3)).toBe(2)
        expect(missingWrongAnswers('fillTo', 6, 4, 3)).toBe(2)
        expect(missingWrongAnswers('fillWrongTo', 5, 4, 3)).toBe(2)
        expect(missingWrongAnswers('fillWrongTo', 2, 4, 3)).toBe(0)
    })
})
