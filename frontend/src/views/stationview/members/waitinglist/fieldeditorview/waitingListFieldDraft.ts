/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {WaitingListField, WaitingListFieldRequest} from '@/api/generated/schema'
import {blankQuestion, questionCoreOf, questionDraftOf, type QuestionDraft} from '@/components/input/questionsettings/questionDraft'

/**
 * A field of a waiting list as it is edited: the shared settings in the shape the shared editor
 * edits, and whether the public form asks it. A field that is not saved yet has no id.
 */
export interface WaitingListFieldDraft extends QuestionDraft {
    isPublic: boolean
}

/** A field nobody has written yet: a line of text without a name, asked on the public form. */
export function blankDraft(): WaitingListFieldDraft {
    return {...blankQuestion(), isPublic: true}
}

/** A saved field, read into the shape it is edited in. */
export function draftOf(field: WaitingListField): WaitingListFieldDraft {
    return {...questionDraftOf(field), isPublic: field.isPublic ?? true}
}

/**
 * The field as it is saved, at the place in the form it stands at. A choice keeps its answers
 * without the empty rows; any other type keeps none, however the type was changed back and forth.
 */
export function requestOf(draft: WaitingListFieldDraft, position: number): WaitingListFieldRequest {
    const {name, fieldType, required, options} = questionCoreOf(draft)
    return {
        name,
        fieldType,
        config: options && options.length > 0 ? {options} : {},
        position,
        required,
        isPublic: draft.isPublic,
    }
}
