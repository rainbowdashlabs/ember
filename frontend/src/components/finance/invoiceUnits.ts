/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/** The unit codes of the e-invoice standard (UN/ECE Recommendation 20) that a station meets most, by their key. */
const UNIT_KEYS: Readonly<Record<string, string>> = {
    C62: 'piece',
    H87: 'piece',
    XPP: 'piece',
    HUR: 'hour',
    DAY: 'day',
    MON: 'month',
    ANN: 'year',
    KGM: 'kilogram',
    LTR: 'litre',
    MTR: 'metre',
    MTK: 'squareMetre',
    KMT: 'kilometre',
    LS: 'lumpSum',
    SET: 'set',
}

/**
 * The translation key of a unit code, or null for a code without one, which is then shown as it came.
 *
 * @param code the unit code of a position, such as C62
 */
export function unitKey(code: string): string | null {
    return UNIT_KEYS[code.toUpperCase()] ?? null
}
