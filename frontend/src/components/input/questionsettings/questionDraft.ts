/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {FieldType} from '@/api/generated/schema'
import {usableOptions} from '@/util/choiceOptions'
import type {QuestionSettingsModel} from './questionSettings'

/**
 * A question of a list a feature asks, as its editor holds it, saved or not yet. A feature that keeps more about a
 * question extends it with its own fields.
 */
export interface QuestionDraft {
    id: number | null
    name: string
    fieldType: FieldType
    settings: QuestionSettingsModel
}

/** A stored question as far as every such list keeps one. */
export interface StoredQuestion {
    id: number
    name: string
    fieldType: FieldType
    required: boolean
    config?: {options?: string[]} | null
}

/** What every such list writes of a question: the trimmed name, the type, whether it must be answered, the answers. */
export interface QuestionCore {
    name: string
    fieldType: FieldType
    required: boolean
    /** The usable answers of a choice; {@code null} for every other type, however answers were typed. */
    options: string[] | null
}

/** A new question, asked as text and not required. */
export function blankQuestion(): QuestionDraft {
    return {id: null, name: '', fieldType: FieldType.TEXT, settings: {}}
}

export function questionDraftOf(field: StoredQuestion): QuestionDraft {
    return {
        id: field.id,
        name: field.name,
        fieldType: field.fieldType,
        settings: {required: field.required, options: [...(field.config?.options ?? [])]},
    }
}

export function questionCoreOf(draft: QuestionDraft): QuestionCore {
    return {
        name: draft.name.trim(),
        fieldType: draft.fieldType,
        required: draft.settings.required ?? false,
        options: draft.fieldType === FieldType.CHOICE ? usableOptions(draft.settings.options ?? []) : null,
    }
}
