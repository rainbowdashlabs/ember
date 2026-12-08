/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import type {CatalogTransferQuestion} from '@/api/generated/schema'
import type {ImportDraft} from '../csvimportview/quizCsvImport'
import {draftsWithImage, isCatalogFile} from './catalogImport'

function draft(title: string, image: string | null, included = true): ImportDraft {
    const question: CatalogTransferQuestion = {
        title,
        description: '',
        quizQuestionType: 'FREE_ANSWER',
        config: {},
        categoryKey: null,
        points: null,
        autoPoints: null,
        position: null,
        image,
        imageUrl: null,
        pictures: null,
        source: null, difficulty: null, explanation: null,
    }
    return {question, rawAnswer: '', answerSeparator: ';', included}
}

describe('isCatalogFile', () => {
    it('takes a plain JSON file and an archive as catalog files', () => {
        expect(isCatalogFile('catalog.json')).toBe(true)
        expect(isCatalogFile('Atemschutz.ZIP')).toBe(true)
    })

    it('leaves a sheet to the column mapping', () => {
        expect(isCatalogFile('questions.csv')).toBe(false)
        expect(isCatalogFile('questions.tsv')).toBe(false)
        expect(isCatalogFile('questions.txt')).toBe(false)
    })
})

describe('draftsWithImage', () => {
    it('keeps the questions going in that bring a main picture', () => {
        const drafts = [draft('a', 'pictures/a.png'), draft('b', null), draft('c', 'pictures/c.png', false)]

        expect(draftsWithImage(drafts).map(entry => entry.question.title)).toEqual(['a'])
    })
})
