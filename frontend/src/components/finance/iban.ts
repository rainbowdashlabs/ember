/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * An IBAN as it is checked and sent: without spaces, in upper case.
 *
 * @param iban the IBAN as typed
 */
export function compactIban(iban: string): string {
    return iban.replace(/\s+/g, '').toUpperCase()
}

/**
 * Whether an IBAN's check digits fit, the way a bank checks them: the first four characters moved to
 * the end, every letter written as a number from 10 to 35, and the whole divisible by 97 with one
 * left over. Only a hint while typing; the server decides.
 *
 * @param iban the IBAN as typed, spaces allowed
 */
export function ibanChecksumFits(iban: string): boolean {
    const compact = compactIban(iban)
    if (!/^[A-Z]{2}\d{2}[A-Z0-9]{10,30}$/.test(compact)) return false
    const rearranged = compact.slice(4) + compact.slice(0, 4)
    let rest = 0
    for (const character of rearranged) {
        const digits = /\d/.test(character) ? character : String(character.charCodeAt(0) - 55)
        for (const digit of digits) rest = (rest * 10 + Number(digit)) % 97
    }
    return rest === 1
}
