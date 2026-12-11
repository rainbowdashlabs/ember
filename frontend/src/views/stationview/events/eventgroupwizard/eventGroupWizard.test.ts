/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {blankPart, eventGroupWizardSteps, initialEventGroupAnswers, remapSetIndexes, type EventGroupWizardAnswers} from './eventGroupWizard'

const steps = eventGroupWizardSteps((id, part) => `${id}.${part}`, {templates: true, partners: true, fee: true})

function validAt(id: string, answers: EventGroupWizardAnswers): boolean {
    return steps.find(step => step.id === id)?.valid?.(answers) ?? true
}

/** What the event group wizard asks and needs before it goes on. */
describe('eventGroupWizard', () => {
    it('asks the blocks before the appointments, a template only where there are templates, a fee only where one may be asked', () => {
        const answers = initialEventGroupAnswers('Termine')
        expect(steps.map(step => step.id)).toEqual(['template', 'about', 'blocks', 'appointments', 'signUp', 'fee', 'who', 'questions', 'partners', 'summary'])
        expect(eventGroupWizardSteps((id, part) => `${id}.${part}`, {templates: false, partners: false, fee: false})
            .filter(step => step.applies?.(answers) ?? true).map(step => step.id))
            .toEqual(['about', 'blocks', 'appointments', 'signUp', 'who', 'questions', 'summary'])
    })

    it('starts with one block of all appointments and needs a name', () => {
        const answers = initialEventGroupAnswers('Termine')
        expect(answers.sets).toEqual([{id: null, name: 'Termine', minimum: 1, maximum: null}])
        expect(validAt('about', answers)).toBe(false)
        expect(validAt('about', {...answers, details: {...answers.details, name: 'Grundlehrgang'}})).toBe(true)
        expect(validAt('blocks', {...answers, sets: [{id: null, name: ' ', minimum: 1, maximum: null}]})).toBe(false)
    })

    it('needs at least one complete appointment in a block that exists', () => {
        const answers = initialEventGroupAnswers('Termine')
        const part = {...blankPart(), name: 'Samstag', start: '2027-03-06T08:00', end: '2027-03-06T16:00'}

        expect(validAt('appointments', answers)).toBe(false)
        expect(validAt('appointments', {...answers, parts: [blankPart()]})).toBe(false)
        expect(validAt('appointments', {...answers, parts: [part]})).toBe(true)
        expect(validAt('appointments', {...answers, parts: [{...part, setIndex: 1}]})).toBe(false)
    })

    it('holds an appointment back that ends before it starts', () => {
        const answers = initialEventGroupAnswers('Termine')
        const backwards = {...blankPart(), name: 'Samstag', start: '2027-03-06T16:00', end: '2027-03-06T08:00'}

        expect(validAt('appointments', {...answers, parts: [backwards]})).toBe(false)
    })

    it('keeps each appointment in its block when blocks are moved, renamed or removed', () => {
        const theory = {name: 'Theorie'}
        const practice = {name: 'Praxis'}
        const parts = [{...blankPart(), setIndex: 0}, {...blankPart(), setIndex: 1}]

        expect(remapSetIndexes(parts, [theory, practice], [practice, theory]).map(p => p.setIndex)).toEqual([1, 0])
        expect(remapSetIndexes(parts, [theory, practice], [{name: 'Grundlagen'}, practice]).map(p => p.setIndex)).toEqual([0, 1])
        expect(remapSetIndexes(parts, [theory, practice], [practice]).map(p => p.setIndex)).toEqual([0, 0])
        expect(remapSetIndexes(parts, [theory], [{name: 'Theorie'}, {name: 'Praxis'}]).map(p => p.setIndex),
            'blocks replaced as a whole, as on resuming a draft, move nothing').toEqual([0, 1])
    })
})
