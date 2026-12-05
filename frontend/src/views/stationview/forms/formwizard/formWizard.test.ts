/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {FormPurpose} from '@/api/generated/schema'
import {formWizardSteps, initialFormAnswers, questionCount, unfittingQuestions} from './formWizard'

const steps = formWizardSteps((id, part) => `${id}.${part}`)
const page = (questions: number) => ({key: 'p', title: '', description: '', after: {kind: 'NEXT'}, questions: Array(questions).fill({})})

function validAt(id: string, answers: ReturnType<typeof initialFormAnswers>): boolean {
    return steps.find(step => step.id === id)?.valid?.(answers) ?? true
}

/** What the form wizard needs before it goes on. */
describe('formWizard', () => {
    it('needs a purpose, a title and a question, and a link after sending that can be offered', () => {
        const answers = initialFormAnswers(null, [page(0)] as never)
        expect(validAt('purpose', answers)).toBe(false)
        expect(validAt('purpose', {...answers, purpose: FormPurpose.POLL})).toBe(true)
        expect(validAt('basics', answers)).toBe(false)
        expect(validAt('basics', {...answers, settings: {...answers.settings, title: 'Abfrage'}})).toBe(true)
        expect(validAt('questions', answers)).toBe(false)
        expect(validAt('questions', {...answers, pages: [page(2)] as never})).toBe(true)
        expect(validAt('after', {...answers, completionLink: 'htt'})).toBe(false)
        expect(validAt('after', {...answers, completionLink: 'https://example.org'})).toBe(true)
    })

    it('starts on the purpose the opening page settled, and counts questions over every page', () => {
        expect(initialFormAnswers(FormPurpose.CONTACT, []).purpose).toBe(FormPurpose.CONTACT)
        expect(questionCount([page(2), page(1)] as never)).toBe(3)
    })

    it('holds back questions the chosen purpose does not offer', () => {
        const rating = {key: 'p', title: '', description: '', after: {kind: 'NEXT'}, questions: [{questionType: 'RATING', title: 'Note'}]}
        const answers = {...initialFormAnswers(FormPurpose.POLL, [rating] as never), settings: {...initialFormAnswers(null, []).settings, title: 'X'}}

        expect(unfittingQuestions(answers.pages, FormPurpose.POLL)).toEqual([])
        expect(validAt('questions', answers)).toBe(true)
        expect(unfittingQuestions(answers.pages, FormPurpose.CONTACT)).toEqual([expect.objectContaining({title: 'Note'})])
        expect(validAt('questions', {...answers, purpose: FormPurpose.CONTACT})).toBe(false)
    })
})
