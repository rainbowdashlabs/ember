/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {
    answersConflict,
    applyExample,
    askedAnswers,
    holdsAnswered,
    initialInventoryAnswers,
    InventoryExamples,
    inventoryWizardSteps,
    keepsSizes,
    type InventoryWizardAnswers,
} from './inventoryWizard'

const allRights = {kindsAndFields: true, requirements: true}
const steps = inventoryWizardSteps((id, part) => `${id}.${part}`, allRights)

function applying(answers: InventoryWizardAnswers, rights = allRights): string[] {
    return inventoryWizardSteps((id, part) => `${id}.${part}`, rights)
        .filter(step => step.applies?.(answers) ?? true).map(step => step.id)
}

function validAt(id: string, answers: InventoryWizardAnswers): boolean {
    const step = steps.find(s => s.id === id)
    return step?.valid?.(answers) ?? true
}

/** What the answers about a new inventory decide: its kind, whether it keeps sizes, and which steps are asked. */
describe('inventoryWizard', () => {
    it('answers the three questions from an example and clears them again when starting empty', () => {
        const clothing = applyExample(initialInventoryAnswers(), InventoryExamples.CLOTHING)
        expect(clothing).toMatchObject({example: 'CLOTHING', sameThing: true, eachMember: true, sized: true, homogeneous: true})
        expect(keepsSizes(clothing)).toBe(true)

        const set = applyExample(clothing, InventoryExamples.SET)
        expect(set).toMatchObject({sameThing: false, eachMember: false, sized: null, homogeneous: false})
        expect(keepsSizes(set)).toBe(false)

        expect(applyExample(set, InventoryExamples.EMPTY)).toMatchObject({sameThing: null, eachMember: null, sized: null, homogeneous: true})
    })

    it('asks sizes and requirements of one thing in many copies, kinds of a collection', () => {
        const clothing = applyExample(initialInventoryAnswers(), InventoryExamples.CLOTHING)
        expect(applying(clothing)).toEqual(['start', 'name', 'holds', 'owner', 'sizes', 'fields', 'requirements', 'summary'])
        expect(applying({...clothing, sized: false})).toEqual(['start', 'name', 'holds', 'owner', 'fields', 'requirements', 'summary'])

        const set = applyExample(initialInventoryAnswers(), InventoryExamples.SET)
        expect(applying(set)).toEqual(['start', 'name', 'holds', 'owner', 'arts', 'fields', 'summary'])
    })

    it('needs the questions answered, a name, sizes where kept and complete kinds and requirements', () => {
        const answers = initialInventoryAnswers()
        expect(validAt('start', answers)).toBe(false)
        expect(validAt('name', {...answers, name: '  '})).toBe(false)
        expect(validAt('name', {...answers, name: 'Jacken'})).toBe(true)
        expect(validAt('sizes', answers)).toBe(false)
        expect(validAt('sizes', {...answers, sizes: ['M']})).toBe(true)
        expect(validAt('arts', {...answers, arts: [{name: '', note: '', icon: null, color: null, fields: []}]})).toBe(false)

        const requirement = {targetType: 'userType' as const, userType: '', groupId: '', stationGroupId: '', quantity: 1}
        expect(validAt('requirements', {...answers, requirements: [requirement]})).toBe(false)
        expect(validAt('requirements', {...answers, requirements: [{...requirement, userType: 'ACTIVE'}]})).toBe(true)
        expect(validAt('requirements', {...answers, requirements: [{...requirement, userType: 'ACTIVE', quantity: 0}]})).toBe(false)
    })

    it('counts the questions as answered once each one that is asked has an answer', () => {
        const answers = initialInventoryAnswers()
        expect(holdsAnswered(answers)).toBe(false)
        expect(holdsAnswered({...answers, sameThing: true, eachMember: false})).toBe(false)
        expect(holdsAnswered({...answers, sameThing: true, eachMember: false, sized: false})).toBe(true)
        expect(holdsAnswered({...answers, sameThing: false, eachMember: false, homogeneous: false})).toBe(true)
    })

    it('asks sizes of the kind chosen, not of the first answer', () => {
        const answers = initialInventoryAnswers()
        expect(holdsAnswered({...answers, sameThing: false, eachMember: false, homogeneous: true}),
            'a collection switched back to one thing in many copies still needs the sizes question').toBe(false)
        expect(holdsAnswered({...answers, sameThing: true, eachMember: false, homogeneous: false}),
            'one thing switched to a collection is not asked about sizes').toBe(true)
    })

    it('asks kinds, fields and requirements only of somebody who may write them', () => {
        const clothing = applyExample(initialInventoryAnswers(), InventoryExamples.CLOTHING)
        const set = applyExample(initialInventoryAnswers(), InventoryExamples.SET)
        const createOnly = {kindsAndFields: false, requirements: false}

        expect(applying(clothing, createOnly)).toEqual(['start', 'name', 'holds', 'owner', 'sizes', 'summary'])
        expect(applying(set, createOnly)).toEqual(['start', 'name', 'holds', 'owner', 'summary'])
        expect(applying(clothing, {kindsAndFields: true, requirements: false}))
            .toEqual(['start', 'name', 'holds', 'owner', 'sizes', 'fields', 'summary'])
    })

    it('leaves out what belongs to a step that is not asked', () => {
        const requirement = {targetType: 'userType' as const, userType: 'MEMBER', groupId: '', stationGroupId: '', quantity: 1}
        const art = {name: 'Funk', note: '', icon: null, color: null, fields: []}
        const answers = {
            ...applyExample(initialInventoryAnswers(), InventoryExamples.CLOTHING),
            sized: false,
            sizes: ['M'],
            arts: [art],
            fields: [{...art, key: 'k', label: 'K'} as never],
            requirements: [requirement],
        }

        expect(askedAnswers(answers, allRights)).toMatchObject({sizes: [], arts: [], requirements: [requirement]})
        expect(askedAnswers(answers, {kindsAndFields: false, requirements: false})).toMatchObject({fields: [], requirements: []})
        expect(askedAnswers({...answers, homogeneous: false}, allRights)).toMatchObject({arts: [art], requirements: []})
    })

    it('sees different things that every member gets as pointing two ways', () => {
        const answers = initialInventoryAnswers()
        expect(answersConflict({...answers, sameThing: false, eachMember: true})).toBe(true)
        expect(answersConflict({...answers, sameThing: true, eachMember: true})).toBe(false)
    })

    it('reads step texts when they are shown', () => {
        const start = steps[0]
        expect(typeof start?.label === 'function' ? start.label(initialInventoryAnswers()) : start?.label).toBe('start.label')
    })
})
