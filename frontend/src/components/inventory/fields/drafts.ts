/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {defaultFieldConfig} from '@/api/inventoryFields'
import {namesMembers} from '@/api/fieldTypes'
import {FieldType, type FieldDefinitionRequest} from '@/api/generated/schema'
import type {DraftField} from './types'
import {harmonizeKey, validFieldKey} from './harmonize'

/** What a new field describes: the whole inventory, one kind in it, or one piece. */
export interface FieldScope {
    artId: number | null
    itemId: number | null
}

/**
 * An empty text field for the given thing, placed after the fields it already has.
 *
 * <p>The fields panel and the creation wizard both start a field from here, so a new field begins the
 * same way wherever it is written.
 *
 * @param sortOrder where it goes among the fields of the same thing
 */
export function newFieldDraft(scope: FieldScope, sortOrder: number): DraftField {
    return {
        artId: scope.artId,
        itemId: scope.itemId,
        key: '',
        label: '',
        fieldType: FieldType.TEXT,
        required: false,
        sortOrder,
        config: defaultFieldConfig(FieldType.TEXT),
        sharedInLending: false,
    }
}

/** Whether the field is shown in lending: a field naming members never is, whatever its switch holds. */
export function sharedInLending(field: DraftField): boolean {
    return field.sharedInLending && !namesMembers(field.fieldType)
}

/**
 * What creating the drafted field sends, for the given kind where the draft was written before the kind
 * existed.
 */
export function fieldCreateRequest(field: DraftField, artId: number | null = field.artId): FieldDefinitionRequest {
    return {
        artId,
        itemId: field.itemId,
        key: field.key,
        label: field.label,
        fieldType: field.fieldType,
        required: field.required,
        sortOrder: field.sortOrder,
        config: field.config,
        sharedInLending: sharedInLending(field),
    }
}

/** A field most inventories want, offered to be added with one click. */
export interface FieldPreset {
    /** The translation key of its label. */
    labelKey: string
    fieldType: FieldType
}

/** The fields offered with one click when fields are written before the inventory exists. */
export const FIELD_PRESETS: FieldPreset[] = [
    {labelKey: 'inventory.fields.presets.serial', fieldType: FieldType.TEXT},
    {labelKey: 'inventory.fields.presets.inspection', fieldType: FieldType.DATE},
    {labelKey: 'inventory.fields.presets.note', fieldType: FieldType.LONG_TEXT},
]

/** A drafted field from a preset, labelled and keyed after it. */
export function presetFieldDraft(scope: FieldScope, sortOrder: number, label: string, fieldType: FieldType): DraftField {
    return {
        ...newFieldDraft(scope, sortOrder),
        key: harmonizeKey(label),
        label,
        fieldType,
        config: defaultFieldConfig(fieldType),
    }
}

/** Whether a drafted field could be saved as it stands: it has a label and a key the backend takes. */
export function draftFieldSavable(field: DraftField): boolean {
    return field.label.trim() !== '' && validFieldKey(field.key)
}

/** Whether a drafted field can be kept beside the others: savable, and with a key none of them has. */
export function draftFieldComplete(field: DraftField, others: DraftField[]): boolean {
    return draftFieldSavable(field) && !others.some(other => other.key === field.key)
}
