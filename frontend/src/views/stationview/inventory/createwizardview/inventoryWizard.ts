/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {InventoryType} from '@/api/generated/schema'
import type {DraftField} from '@/components/inventory/fields/types'
import type {WizardStep} from '@/components/wizard/useWizard'
import {targetChosen, type RequirementTarget} from '../requirementsview/types'

/** An example a new inventory can start from, which answers the questions about what it holds. */
export const InventoryExamples = {
    CLOTHING: 'CLOTHING',
    SET: 'SET',
    EMPTY: 'EMPTY',
} as const

export type InventoryExample = (typeof InventoryExamples)[keyof typeof InventoryExamples]

/** One kind of thing in a new collection, written down before the collection exists. */
export interface DraftArt {
    name: string
    note: string
    icon: string | null
    color: string | null
    fields: DraftField[]
}

/** Who should have how many pieces of a new inventory, written down before it exists. */
export interface DraftRequirement extends RequirementTarget {
    quantity: number
}

/** Every answer the inventory wizard asks. */
export interface InventoryWizardAnswers {
    example: InventoryExample | null
    name: string
    icon: string | null
    color: string | null
    /** Whether every piece is the same thing, only one more copy of it. */
    sameThing: boolean | null
    /** Whether every member gets one of them. */
    eachMember: boolean | null
    /** Whether the thing comes in sizes; asked only where every piece is the same thing. */
    sized: boolean | null
    /** The kind the answers lead to, which the reader may still change: one thing in many copies, or a collection. */
    homogeneous: boolean
    owner: InventoryType
    sizes: string[]
    arts: DraftArt[]
    fields: DraftField[]
    requirements: DraftRequirement[]
}

/** The answers of a wizard nobody has started: an inventory of one thing in many copies, owned by the station. */
export function initialInventoryAnswers(): InventoryWizardAnswers {
    return {
        example: null,
        name: '',
        icon: null,
        color: null,
        sameThing: null,
        eachMember: null,
        sized: null,
        homogeneous: true,
        owner: InventoryType.INTERNAL,
        sizes: [],
        arts: [],
        fields: [],
        requirements: [],
    }
}

/**
 * Fills in what an example answers. Starting empty clears the three questions again, so nothing the
 * reader did not choose stays answered.
 */
export function applyExample(answers: InventoryWizardAnswers, example: InventoryExample): InventoryWizardAnswers {
    switch (example) {
        case InventoryExamples.CLOTHING:
            return {...answers, example, sameThing: true, eachMember: true, sized: true, homogeneous: true}
        case InventoryExamples.SET:
            return {...answers, example, sameThing: false, eachMember: false, sized: null, homogeneous: false}
        case InventoryExamples.EMPTY:
            return {...answers, example, sameThing: null, eachMember: null, sized: null, homogeneous: true}
    }
}

/** Whether the inventory keeps sizes, which only one of one thing in many copies does. */
export function keepsSizes(answers: InventoryWizardAnswers): boolean {
    return answers.homogeneous && answers.sized === true
}

/**
 * Whether the answers point two ways: different things, of which every member gets one. That is usually
 * two inventories, one for what members get and one for the rest.
 */
export function answersConflict(answers: InventoryWizardAnswers): boolean {
    return answers.sameThing === false && answers.eachMember === true
}

/**
 * Whether the questions about what the inventory holds are all answered. Sizes are asked of the kind that
 * was chosen, not of the first answer, since the reader may choose the other kind after all.
 */
export function holdsAnswered(answers: InventoryWizardAnswers): boolean {
    if (answers.sameThing === null || answers.eachMember === null) return false
    return !answers.homogeneous || answers.sized !== null
}

/**
 * What the person creating may write besides the inventory and its sizes. Kinds and fields take the right
 * to edit inventories, requirements the right to manage them; a step nobody could save is not asked.
 */
export interface InventoryWizardRights {
    kindsAndFields: boolean
    requirements: boolean
}

/** The answers as they are created and summed up: whatever belongs to a step that is not asked is left out. */
export function askedAnswers(answers: InventoryWizardAnswers, rights: InventoryWizardRights): InventoryWizardAnswers {
    return {
        ...answers,
        sizes: keepsSizes(answers) ? answers.sizes : [],
        arts: !answers.homogeneous && rights.kindsAndFields ? answers.arts : [],
        fields: rights.kindsAndFields ? answers.fields : [],
        requirements: answers.homogeneous && rights.requirements ? answers.requirements : [],
    }
}

/** Which step a wizard step is, so the view and the summary can name them. */
export const InventoryWizardSteps = {
    START: 'start',
    NAME: 'name',
    HOLDS: 'holds',
    OWNER: 'owner',
    SIZES: 'sizes',
    ARTS: 'arts',
    FIELDS: 'fields',
    REQUIREMENTS: 'requirements',
    SUMMARY: 'summary',
} as const

/**
 * The steps of the inventory wizard, in order.
 *
 * <p>Sizes are asked only of one thing in many copies that comes in sizes, kinds only of a collection,
 * and requirements only of one thing in many copies: a collection is not something everybody needs one of.
 * Kinds, fields and requirements are asked only of somebody who may write them.
 *
 * @param text the translated texts of a step, by its id and the text's name, read whenever they are shown
 */
export function inventoryWizardSteps(
    text: (stepId: string, part: 'label' | 'title' | 'explanation') => string,
    rights: InventoryWizardRights,
): WizardStep<InventoryWizardAnswers>[] {
    const step = (id: string, rest: Partial<WizardStep<InventoryWizardAnswers>> = {}): WizardStep<InventoryWizardAnswers> => ({
        id,
        label: () => text(id, 'label'),
        title: () => text(id, 'title'),
        explanation: () => text(id, 'explanation'),
        ...rest,
    })
    const s = InventoryWizardSteps
    return [
        step(s.START, {valid: a => a.example !== null}),
        step(s.NAME, {valid: a => a.name.trim() !== ''}),
        step(s.HOLDS, {valid: holdsAnswered}),
        step(s.OWNER),
        step(s.SIZES, {applies: keepsSizes, valid: a => a.sizes.length > 0}),
        step(s.ARTS, {applies: a => !a.homogeneous && rights.kindsAndFields, optional: true, valid: a => a.arts.every(art => art.name.trim() !== '')}),
        step(s.FIELDS, {applies: () => rights.kindsAndFields, optional: true}),
        step(s.REQUIREMENTS, {
            applies: a => a.homogeneous && rights.requirements,
            optional: true,
            valid: a => a.requirements.every(requirement => targetChosen(requirement) && requirement.quantity >= 1),
        }),
        step(s.SUMMARY),
    ]
}
