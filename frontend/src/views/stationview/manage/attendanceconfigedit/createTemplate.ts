/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {attendance} from '@/api'
import type {StationUserType, TemplateFieldRequest, TemplateGroupEntry, TimeRuleInput} from '@/api/generated/schema'

/** A part of a new attendance template that is written after the template itself. */
export const TemplateParts = {
    USER_TYPES: 'userTypes',
    GROUPS: 'groups',
    FIELDS: 'fields',
    TIME_RULES: 'timeRules',
} as const

export type TemplatePart = (typeof TemplateParts)[keyof typeof TemplateParts]

/**
 * Whether a template's name is given, spaces not counting. The template editor and the creation wizard
 * both hold a template back by this, and both save the name trimmed.
 */
export function templateNameGiven(name: string): boolean {
    return name.trim() !== ''
}

/** Everything a new attendance template is made with. */
export interface NewTemplate {
    name: string
    userTypes: StationUserType[]
    groups: TemplateGroupEntry[]
    fields: TemplateFieldRequest[]
    timeRules: TimeRuleInput[]
}

/** How creating went once the template itself exists. */
export interface TemplateCreation {
    templateId: number
    /** The part that could not be written in full, or null where everything is there. */
    failedPart: TemplatePart | null
    error: unknown
}

/**
 * Creates an attendance template and then its member types, groups, fields and time rules, in that order
 * and through the routes the editor uses. Copying a template and the creation wizard both create through
 * here, so a template is put together the same way in both.
 *
 * <p>The template itself failing throws, since nothing exists yet. Once it exists a failing part stops the
 * rest and is returned instead: the template is there, and a reader shown plainly that creating failed
 * would create it a second time. Empty parts are not written at all.
 */
export async function createTemplateWithParts(template: NewTemplate): Promise<TemplateCreation> {
    const created = await attendance.createTemplate({name: template.name.trim()})
    const templateId = created.id

    const parts: [TemplatePart, () => Promise<unknown>][] = [
        [TemplateParts.USER_TYPES, async () => {
            if (template.userTypes.length > 0) await attendance.setTemplateUserTypes(templateId, {userTypes: template.userTypes})
        }],
        [TemplateParts.GROUPS, async () => {
            if (template.groups.length > 0) await attendance.setTemplateGroups(templateId, {groups: template.groups})
        }],
        [TemplateParts.FIELDS, async () => {
            for (const field of template.fields) await attendance.createTemplateField(templateId, field)
        }],
        [TemplateParts.TIME_RULES, async () => {
            if (template.timeRules.length > 0) await attendance.setTemplateTimeRules(templateId, {rules: template.timeRules})
        }],
    ]

    for (const [part, write] of parts) {
        try {
            await write()
        } catch (error) {
            return {templateId, failedPart: part, error}
        }
    }
    return {templateId, failedPart: null, error: null}
}
