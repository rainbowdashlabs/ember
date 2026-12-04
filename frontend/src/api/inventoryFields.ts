/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {createScopedCrudResource} from './crud'
import {
    FieldType,
    type FieldConfig,
    type FieldDefinitionRequest,
    type FieldUpdateRequest,
    type InventoryFieldDefinition,
} from './generated/schema'

const fields = createScopedCrudResource<
    InventoryFieldDefinition,
    FieldDefinitionRequest,
    FieldUpdateRequest
>((inventoryId: number) => `/inventories/${inventoryId}/fields`)

export const listFields = fields.list
export const createField = fields.create
export const updateField = fields.update
export const deleteField = fields.remove

/**
 * The fields that describe one piece, with the collision rule already applied by the backend.
 *
 * Where one key is defined for the inventory, for the piece's kind and for the piece itself, the
 * narrowest definition is the one that comes back. A value the piece holds under a key that is not
 * in this list belongs to a kind it no longer has: it stays recorded and stays off the screen.
 */
export async function listItemFields(itemId: number): Promise<InventoryFieldDefinition[]> {
    const res = await client.get<InventoryFieldDefinition[]>(`/inventory-items/${itemId}/fields`)
    return res.data
}

/**
 * The fields one piece would carry under the kind chosen for it in a form, before that is saved.
 *
 * Under its own kind it is the ordinary answer. Under another kind the backend lays the fields out
 * as if the piece had that kind. Without a kind, which is also the case for a kind only typed into
 * the picker and not written down yet, the piece keeps the inventory's fields and its own.
 */
export async function listItemFieldsForKind(
    item: {id: number; inventoryId: number; artId?: number | null},
    artId: number | null,
): Promise<InventoryFieldDefinition[]> {
    if (artId === (item.artId ?? null)) return listItemFields(item.id)
    const params = artId != null ? {artId} : {noKind: true}
    const res = await client.get<InventoryFieldDefinition[]>(`/inventory-items/${item.id}/fields`, {params})
    return res.data
}

/**
 * The fields a new piece of the inventory gets: the inventory's own and, with a kind chosen, that
 * kind's, the narrowest winning where one key is defined twice.
 */
export async function listNewPieceFields(inventoryId: number, artId: number | null): Promise<InventoryFieldDefinition[]> {
    const res = await client.get<InventoryFieldDefinition[]>(`/inventories/${inventoryId}/fields/resolved`, {
        params: artId != null ? {artId} : {},
    })
    return res.data
}

/** The words every yes/no field starts with, which count as no words of its own. */
const STARTING_BOOLEAN_LABELS = {yes: 'Yes', no: 'No'} as const

/**
 * What a yes/no field calls a yes and a no: its own words where it has some, the station's words
 * otherwise. An empty label and the words every field starts with count as none, which is the rule
 * the lending answer writes its values by as well.
 *
 * @param config the field's settings
 * @param t      the translation function
 * @return the words for a yes and a no
 */
export function fieldBooleanLabels(config: FieldConfig, t: (key: string) => string): {yes: string, no: string} {
    const own = config.kind === 'BOOLEAN' ? config : null
    const yes = own?.trueLabel?.trim()
    const no = own?.falseLabel?.trim()
    return {
        yes: yes && yes !== STARTING_BOOLEAN_LABELS.yes ? yes : t('common.yes'),
        no: no && no !== STARTING_BOOLEAN_LABELS.no ? no : t('common.no'),
    }
}

export interface NumberFieldViolation {
    limit: 'min' | 'max'
    bound: number
}

export function numberFieldViolation(
    def: InventoryFieldDefinition,
    value: unknown,
): NumberFieldViolation | null {
    if (def.config.kind !== 'NUMBER') return null
    if (value === undefined || value === null || value === '') return null
    const num = Number(value)
    if (Number.isNaN(num)) return null
    if (def.config.min != null && num < def.config.min) return {limit: 'min', bound: def.config.min}
    if (def.config.max != null && num > def.config.max) return {limit: 'max', bound: def.config.max}
    return null
}

export function hasInvalidFieldValues(
    defs: InventoryFieldDefinition[],
    values: Record<string, unknown>,
): boolean {
    return defs.some(def => numberFieldViolation(def, values[def.key]) !== null)
}

/** The settings a field of an inventory starts with; a type an inventory does not offer starts as text. */
export function defaultFieldConfig(type: FieldType): FieldConfig {
    switch (type) {
        case FieldType.DATE:
            return {kind: 'DATE'}
        case FieldType.CHOICE:
            return {kind: 'CHOICE', options: []}
        case FieldType.NUMBER:
            return {kind: 'NUMBER', min: null, max: null, step: null, unit: ''}
        case FieldType.BOOLEAN:
            return {kind: 'BOOLEAN', trueLabel: 'Yes', falseLabel: 'No'}
        default:
            return {kind: 'TEXT', multiline: false, maxLength: 200}
    }
}
