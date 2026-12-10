/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {eventWizardSteps, initialEventAnswers, type EventWizardAnswers} from './eventWizard'

const all = {templates: true, partners: true, fee: true}

function stepIds(offers = all): string[] {
    return eventWizardSteps((id, part) => `${id}.${part}`, offers)
        .filter(step => step.applies?.(initialEventAnswers()) ?? true)
        .map(step => step.id)
}

function validAt(id: string, answers: EventWizardAnswers): boolean {
    return eventWizardSteps((stepId, part) => `${stepId}.${part}`, all).find(step => step.id === id)?.valid?.(answers) ?? true
}

/** Which steps the appointment wizard asks, and what it needs before it goes on. */
describe('eventWizard', () => {
    it('asks for a template only where there are templates, sharing only where there are partners, and a fee only where one may be asked', () => {
        expect(stepIds()).toEqual(['template', 'what', 'attendance', 'where', 'who', 'registration', 'fee', 'partners', 'summary'])
        expect(stepIds({templates: false, partners: false, fee: false})).toEqual(['what', 'attendance', 'where', 'who', 'registration', 'summary'])
    })

    it('goes on from the template step once the reader chose how to start', () => {
        expect(validAt('template', initialEventAnswers())).toBe(false)
        expect(validAt('template', {...initialEventAnswers(), started: true})).toBe(true)
    })

    it('needs a name, a start and an end not before it', () => {
        const answers = initialEventAnswers()
        const form = {...answers.form, name: 'Übung', startTime: '2026-12-10T19:00', endTime: '2026-12-10T21:00'}

        expect(validAt('what', answers)).toBe(false)
        expect(validAt('what', {...answers, form})).toBe(true)
        expect(validAt('what', {...answers, form: {...form, endTime: '2026-12-10T18:00'}})).toBe(false)
    })
})
