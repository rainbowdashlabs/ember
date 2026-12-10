/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FieldChange, RentalField} from '@/api/generated/schema'
import {blankQuestion, questionCoreOf, questionDraftOf, type QuestionDraft} from '@/components/input/questionsettings/questionDraft'

/** A question for guests as the editor holds it, saved or not yet. */
export interface RentalFieldDraft extends QuestionDraft {
    /** Kept as it was, since the editor does not show it and a rewrite would otherwise drop it. */
    placeholder: string | null
}

export function blankRentalField(): RentalFieldDraft {
    return {...blankQuestion(), placeholder: null}
}

export function rentalFieldDraftOf(field: RentalField): RentalFieldDraft {
    return {...questionDraftOf(field), placeholder: field.config?.placeholder ?? null}
}

/** What the server is sent for a question; only a choice carries options. */
export function rentalFieldChangeOf(draft: RentalFieldDraft): FieldChange {
    return {...questionCoreOf(draft), placeholder: draft.placeholder}
}
