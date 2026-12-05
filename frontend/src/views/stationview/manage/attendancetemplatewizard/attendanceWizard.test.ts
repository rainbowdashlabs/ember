/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {FieldType, StationUserType} from '@/api/generated/schema'
import {emptyDraft} from '@/components/attendance/timerules/timeRuleDraft'
import {blankDraft} from '../attendanceconfigedit/attendanceFieldDraft'
import {attendanceWizardSteps, initialAttendanceAnswers, templateOf} from './attendanceWizard'

const steps = attendanceWizardSteps((id, part) => `${id}.${part}`)

function validAt(id: string, answers: ReturnType<typeof initialAttendanceAnswers>): boolean {
    return steps.find(step => step.id === id)?.valid?.(answers) ?? true
}

/** What the answers about a new attendance template need, and the template they make. */
describe('attendanceWizard', () => {
    it('needs a name, named fields and time rules for somebody', () => {
        const answers = initialAttendanceAnswers()
        expect(validAt('name', answers)).toBe(false)
        expect(validAt('name', {...answers, name: 'Dienst'})).toBe(true)
        expect(validAt('fields', {...answers, fields: [blankDraft()]})).toBe(false)
        expect(validAt('fields', {...answers, fields: [{...blankDraft(), name: 'Thema'}]})).toBe(true)
        expect(validAt('time', {...answers, timeRules: [emptyDraft()]})).toBe(false)
        expect(validAt('who', answers)).toBe(true)
    })

    it('turns the answers into the template, the fields numbered in order', () => {
        const template = templateOf({
            ...initialAttendanceAnswers(),
            name: 'Dienst',
            userTypes: [StationUserType.MEMBER],
            fields: [{...blankDraft(), name: 'Thema'}, {...blankDraft(), name: 'Leitung', fieldType: FieldType.MEMBER}],
        })

        expect(template).toMatchObject({name: 'Dienst', userTypes: ['MEMBER'], groups: [], timeRules: []})
        expect(template.fields.map(field => [field.name, field.position])).toEqual([['Thema', 0], ['Leitung', 1]])
    })

    it('turns drafted time rules into the rules the template keeps', () => {
        const drafted = {...emptyDraft(), label: ' Ausbilder ', preparationMinutes: 30,
            audience: {userTypes: [], groupIds: [3], tagIds: [], memberIds: [], mode: 'OR' as const}}

        expect(templateOf({...initialAttendanceAnswers(), name: 'Dienst', timeRules: [drafted]}).timeRules).toEqual([
            {label: 'Ausbilder', preparationMinutes: 30, followUpMinutes: 0, audience: drafted.audience},
        ])
    })
})
