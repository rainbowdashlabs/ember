/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {memberConstraintOf, namesMembers} from '@/api/fieldTypes'
import {FieldType, type AppointmentField, type AttendanceTemplateField, type EventFieldEntry, type EventQuestionSettings} from '@/api/generated/schema'
import type {QuestionSetting, QuestionSettingsModel} from '@/components/input/questionsettings/questionSettings'
import {usableOptions} from '@/util/choiceOptions'

/**
 * Who answers a question of an appointment: the organiser once for the appointment, or every
 * registrant for themselves. The two keep their settings in one record, and each uses its own part.
 */
export type EventQuestionMode = 'organiser' | 'registrant'

/**
 * A question as either editor holds it. An appointment's own question carries an answer, a tie to the
 * attendance sheet and whether readers outside see it; a registration question carries none of those,
 * so it is the same shape with those left out.
 */
export type EventQuestionDraft = EventFieldEntry

/** The shared settings each kind of question offers; what is only its own stays on its editor. */
export const SHARED_SETTINGS: Record<EventQuestionMode, readonly QuestionSetting[]> = {
    organiser: ['options', 'members'],
    registrant: ['options', 'required', 'default', 'bounds'],
}

/** The settings of a question that carries none of its own. */
export function emptySettings(): EventQuestionSettings {
    return {selfRegistration: false, perDate: false, required: false, managersOnly: false, calendarLocation: false}
}

/**
 * The questions with the given one as the only location the calendar shows, where it has just
 * become that location; the others give it up, since a calendar entry has one place.
 *
 * @param fields the questions after the change
 * @param index  the question that changed
 * @param before the same question before the change
 */
export function withOneCalendarLocation<T extends EventQuestionDraft>(fields: T[], index: number, before: T | undefined): T[] {
    const changed = fields[index]
    if (!changed?.config?.calendarLocation || before?.config?.calendarLocation) return fields
    return fields.map((field, at) => at === index || !field.config?.calendarLocation
        ? field
        : {...field, config: {...field.config, calendarLocation: false}})
}

/** A question nobody has written yet: a line of text without a name. */
export function blankQuestion(): EventQuestionDraft {
    return {name: '', fieldType: FieldType.TEXT, config: emptySettings(), value: '', overview: false, attendanceFieldId: null}
}

/** The shared part of a question's settings, in the shape the shared settings editor edits. */
export function settingsModelOf(config: EventQuestionSettings | null | undefined): QuestionSettingsModel {
    const settings = config ?? emptySettings()
    return {
        required: settings.required,
        defaultValue: settings.defaultValue ?? null,
        options: settings.options ?? [],
        min: settings.min ?? null,
        max: settings.max ?? null,
        groupId: settings.groupId ?? null,
        userType: settings.userType ?? null,
        tagId: settings.tagId ?? null,
    }
}

/** The settings with the shared part written back into them. */
export function withSettingsModel(
    config: EventQuestionSettings | null | undefined,
    model: QuestionSettingsModel,
): EventQuestionSettings {
    return {
        ...(config ?? emptySettings()),
        required: model.required ?? false,
        defaultValue: model.defaultValue ?? undefined,
        options: model.options,
        min: model.min ?? undefined,
        max: model.max ?? undefined,
        groupId: model.groupId ?? undefined,
        userType: model.userType ?? undefined,
        tagId: model.tagId ?? undefined,
    }
}

/**
 * A question as it is saved: only the settings its type means something for.
 *
 * <p>The editor keeps a choice's empty rows and a member field's group while the type is changed back
 * and forth, so nothing typed is lost to a slip of the select. What is saved is only what the type
 * reads: the choices without the empty rows, the group, user type or tag the type names, and whether
 * members put themselves in only for a member field.
 */
export function asSaved<T extends EventQuestionDraft>(question: T): T {
    const type: FieldType = question.fieldType ?? FieldType.TEXT
    const settings = question.config ?? emptySettings()
    const constraint = memberConstraintOf(type)
    const options = usableOptions(settings.options ?? [])
    return {
        ...question,
        fieldType: type,
        config: {
            ...settings,
            options: type === FieldType.CHOICE && options.length > 0 ? options : undefined,
            groupId: constraint === 'group' ? settings.groupId : undefined,
            userType: constraint === 'userType' ? settings.userType : undefined,
            tagId: constraint === 'tag' ? settings.tagId : undefined,
            selfRegistration: namesMembers(type) && settings.selfRegistration,
            perDate: namesMembers(type) && settings.perDate,
            min: type === FieldType.NUMBER ? settings.min : undefined,
            max: type === FieldType.NUMBER ? settings.max : undefined,
        },
    }
}

/** A stored field as the editor holds it, without the id of wherever it is stored. */
export function entryOf(field: AppointmentField): EventFieldEntry {
    return {
        name: field.name,
        fieldType: field.fieldType,
        config: field.config,
        value: field.value,
        overview: field.overview,
        attendanceFieldId: field.attendanceFieldId ?? null,
        isPublic: field.isPublic,
    }
}

/** The fields worth saving, each in the shape it is saved in: one without a name is left out. */
export function namedEntries<T extends EventQuestionDraft>(fields: T[]): T[] {
    return fields.filter(field => field.name?.trim()).map(asSaved)
}

/**
 * Whether an organiser's question offers its answer where it is edited.
 *
 * <p>A question needs a name before it can be answered. One that names a member can only be answered
 * where the members are known: the template editor knows the questions but not who is in the station,
 * and a person is not something a template should answer with anyway.
 *
 * @param question    the question
 * @param showValue   whether the editor shows answers at all
 * @param knowsMembers whether the members of the station are known here
 */
export function offersFieldValue(question: EventQuestionDraft, showValue: boolean, knowsMembers: boolean): boolean {
    return showValue
        && (question.name ?? '').trim() !== ''
        && (!namesMembers(question.fieldType) || knowsMembers)
}

/** A field nearly every appointment has, added with one click. */
export interface QuickField {
    name: string
    fieldType: FieldType
    overview: boolean
    isPublic: boolean
    /** Whether the field is where people meet, which the calendar shows as the appointment's location. */
    calendarLocation?: boolean
}

/**
 * The fields offered for one-click adding, in the order they are offered. Where the appointment
 * happens and where people meet are place fields, so they can carry a pin on the map; the meeting
 * point is the location the calendar shows.
 */
export const QUICK_FIELDS: readonly QuickField[] = [
    {name: 'Ort', fieldType: FieldType.LOCATION, overview: true, isPublic: true},
    {name: 'Treffpunkt', fieldType: FieldType.LOCATION, overview: true, isPublic: true, calendarLocation: true},
    {name: 'Thema', fieldType: FieldType.TEXT, overview: true, isPublic: false},
]

/**
 * The fields with a quick field added at the end. A meeting point only becomes the calendar's location
 * where no other field is. The field list and the creation wizard's place step both add quick fields
 * through this.
 */
export function withQuickField(fields: EventFieldEntry[], quick: QuickField): EventFieldEntry[] {
    const calendarLocation = Boolean(quick.calendarLocation)
        && !fields.some(field => field.fieldType === FieldType.LOCATION && field.config?.calendarLocation)
    return [...fields, {
        ...blankQuestion(),
        name: quick.name,
        fieldType: quick.fieldType,
        overview: quick.overview,
        isPublic: quick.isPublic,
        config: {...emptySettings(), calendarLocation},
    }]
}

/**
 * The fields with one field of the attendance sheet taken over at the end, tied to the sheet: name, type and
 * settings come across as they are, and the answer given at the appointment fills the sheet's field in when the
 * attendance is taken. A place the quick fields would make the calendar's location, such as a meeting point, is
 * made it here too where no other field is.
 */
export function withAttendanceField(fields: EventFieldEntry[], field: AttendanceTemplateField): EventFieldEntry[] {
    const quick = QUICK_FIELDS.find(candidate => candidate.name.toLowerCase() === field.name.trim().toLowerCase())
    const calendarLocation = field.fieldType === FieldType.LOCATION && Boolean(quick?.calendarLocation)
        && !fields.some(entry => entry.fieldType === FieldType.LOCATION && entry.config?.calendarLocation)
    return [...fields, {
        name: field.name,
        fieldType: field.fieldType,
        config: {
            ...emptySettings(),
            options: field.config.options ?? undefined,
            groupId: field.config.groupId ?? undefined,
            width: field.config.width ?? undefined,
            calendarLocation,
        },
        value: '',
        overview: quick?.overview ?? false,
        isPublic: quick?.isPublic,
        attendanceFieldId: field.id,
    }]
}

/** Whether a field holds where something happens, which is what the quick fields for places add. */
export function isPlaceField(field: Pick<EventFieldEntry, 'fieldType'>): boolean {
    return field.fieldType === FieldType.LOCATION
}

/** The fields with one replaced, keeping a single meeting point the calendar shows. */
export function withFieldReplaced(fields: EventFieldEntry[], index: number, field: EventFieldEntry): EventFieldEntry[] {
    const updated = [...fields]
    const replaced = updated[index]
    updated[index] = field
    return withOneCalendarLocation(updated, index, replaced)
}
