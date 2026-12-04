/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {isYes} from '@/util/questions'
import {
    FieldType, type FieldValue, type InventoryFieldDefinition, type InventoryItemMetadata,
} from '@/api/generated/schema'

/**
 * The metadata attached to an inventory item, or an empty one where the item carries none, so
 * callers can bind directly to the result.
 */
export function parseItemMetadata(raw: InventoryItemMetadata | null | undefined): InventoryItemMetadata {
    return {fields: raw?.fields ?? {}}
}

/**
 * One editor value as the field value of its type, or null where there is nothing to keep.
 *
 * <p>The editors hand back what their inputs hold, which for a number can still be the text that
 * was typed. The value is turned into what the field's type stores, so the payload holds what the
 * backend reads rather than whatever the input happened to produce.
 */
export function fieldValueOf(type: FieldType, value: unknown): FieldValue | null {
    if (value === undefined || value === null || value === '') return null
    switch (type) {
        case FieldType.NUMBER: {
            const num = Number(value)
            return Number.isNaN(num) ? null : {kind: 'NUMBER', value: num}
        }
        case FieldType.BOOLEAN:
            return {kind: 'BOOLEAN', value: isYes(value)}
        case FieldType.DATE:
            return {kind: 'DATE', value: String(value)}
        case FieldType.CHOICE:
            return {kind: 'CHOICE', value: String(value)}
        default:
            return {kind: 'TEXT', value: String(value)}
    }
}

/**
 * The values a form shows once its fields are laid out anew, for example after another kind was
 * chosen.
 *
 * <p>What was typed stays where the new fields share its key; a new field shows what the piece has
 * stored under its key, or nothing. Values under keys the new fields do not have are left out of the
 * form and stay on the piece, since the save sends only the keys it shows.
 *
 * @param defs   the fields now shown
 * @param typed  what the form held so far, per key
 * @param stored what the piece has stored, per key
 */
export function layOutFieldValues(
    defs: InventoryFieldDefinition[],
    typed: Record<string, unknown>,
    stored: Record<string, unknown>,
): Record<string, unknown> {
    const values: Record<string, unknown> = {}
    for (const def of defs) {
        values[def.key] = def.key in typed ? typed[def.key] : stored[def.key] ?? null
    }
    return values
}

/** What a piece has stored per key, as the plain values its form works with. */
export function storedFieldValues(raw: InventoryItemMetadata | null | undefined): Record<string, unknown> {
    const values: Record<string, unknown> = {}
    for (const [key, field] of Object.entries(parseItemMetadata(raw).fields)) values[key] = field.value
    return values
}

/**
 * Builds the structured item metadata payload to send to the API. Skips empty /
 * null / undefined values so the stored blob stays small.
 *
 * @param defs   the inventory's field schema; each def's {@code key} and
 *               {@code fieldType} drive the output entry
 * @param values the editor's current per-key values
 */
export function buildItemMetadata(
    defs: InventoryFieldDefinition[],
    values: Record<string, unknown>,
): InventoryItemMetadata {
    const fields: Record<string, FieldValue> = {}
    for (const def of defs) {
        const value = fieldValueOf(def.fieldType, values[def.key])
        if (value) fields[def.key] = value
    }
    return {fields}
}
