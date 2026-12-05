/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {StationUserType, TemplateGroupEntry} from '@/api/generated/schema'
import {inputOf, savable, type TimeRuleDraft} from '@/components/attendance/timerules/timeRuleDraft'
import type {WizardStep} from '@/components/wizard/useWizard'
import {fieldsSavable, requestOf, type AttendanceFieldDraft} from '../attendanceconfigedit/attendanceFieldDraft'
import {templateNameGiven, type NewTemplate} from '../attendanceconfigedit/createTemplate'

/** Every answer the attendance template wizard asks. */
export interface AttendanceWizardAnswers {
    name: string
    userTypes: StationUserType[]
    groups: TemplateGroupEntry[]
    fields: AttendanceFieldDraft[]
    timeRules: TimeRuleDraft[]
}

/** The answers of a wizard nobody has started: a template with a name still to give and nothing else. */
export function initialAttendanceAnswers(): AttendanceWizardAnswers {
    return {name: '', userTypes: [], groups: [], fields: [], timeRules: []}
}

/** Which step a wizard step is, so the view and the summary can refer to them. */
export const AttendanceWizardSteps = {
    NAME: 'name',
    WHO: 'who',
    FIELDS: 'fields',
    TIME: 'time',
    SUMMARY: 'summary',
} as const

/**
 * The steps of the attendance template wizard, in order. Whom the sheet lists, its fields and the
 * preparation and follow-up time may all be left for later; a field needs a name and a time rule
 * somebody it is for, as in the editor.
 *
 * @param text the translated texts of a step, by its id and the text's name, read whenever they are shown
 */
export function attendanceWizardSteps(text: (stepId: string, part: 'label' | 'title' | 'explanation') => string):
    WizardStep<AttendanceWizardAnswers>[] {
    const step = (id: string, rest: Partial<WizardStep<AttendanceWizardAnswers>> = {}): WizardStep<AttendanceWizardAnswers> => ({
        id,
        label: () => text(id, 'label'),
        title: () => text(id, 'title'),
        explanation: () => text(id, 'explanation'),
        ...rest,
    })
    const s = AttendanceWizardSteps
    return [
        step(s.NAME, {valid: a => templateNameGiven(a.name)}),
        step(s.WHO, {optional: true}),
        step(s.FIELDS, {optional: true, valid: a => fieldsSavable(a.fields)}),
        step(s.TIME, {optional: true, valid: a => savable(a.timeRules)}),
        step(s.SUMMARY),
    ]
}

/** The template the answers describe, in the shape creating it takes. */
export function templateOf(answers: AttendanceWizardAnswers): NewTemplate {
    return {
        name: answers.name,
        userTypes: answers.userTypes,
        groups: answers.groups,
        fields: answers.fields.map((field, position) => requestOf(field, position)),
        timeRules: answers.timeRules.map(inputOf),
    }
}
