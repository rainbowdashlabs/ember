/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Placeholder} from '@/api/generated/schema'

const SINGLE_PLACEHOLDER = /^\{\{\s*([A-Za-z0-9_.]+)\s*\}\}$/

/**
 * The values a check can compare its filled text with, where its text is exactly one placeholder that fills
 * in one of a fixed set, such as the answers of a choice or a gender question. Any other text can fill in
 * anything, and its value is typed freely.
 *
 * @param text         the text of the check field or the check box
 * @param placeholders the catalogue of the template
 * @returns the values as a filled text holds them, or null where the value is typed freely
 */
export function checkValuesOf(text: string | null, placeholders: readonly Placeholder[]): readonly string[] | null {
    const key = SINGLE_PLACEHOLDER.exec((text ?? '').trim())?.[1]
    if (!key) return null
    const values = placeholders.find(placeholder => placeholder.key === key)?.values ?? []
    return values.length > 0 ? values : null
}

/**
 * A picked value as the template keeps it: without surrounding blanks, and null where nothing is left, which
 * ticks the check on any text meaning yes.
 *
 * @param value the value as typed or chosen
 */
export function keptCheckValue(value: string | null | undefined): string | null {
    const kept = (value ?? '').trim()
    return kept.length > 0 ? kept : null
}
