/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {electronicFormatIBAN, friendlyFormatIBAN, isValidIBAN} from 'ibantools'

/**
 * An IBAN as it is checked and sent: without spaces of any kind (a non-breaking one pasted from a web page
 * included), in upper case.
 *
 * @param iban the IBAN as typed
 */
export function compactIban(iban: string): string {
    return electronicFormatIBAN(iban.replace(/\s+/g, '')) ?? ''
}

/**
 * Whether an IBAN is one a bank could hold: its check digits fit, and it has the length and the shape its country
 * prescribes. Only a hint while typing; the server decides.
 *
 * @param iban the IBAN as typed, spaces allowed
 */
export function ibanChecksumFits(iban: string): boolean {
    return isValidIBAN(compactIban(iban))
}

/**
 * An IBAN in blocks of four, the way it is printed; also for a stored value that is no valid IBAN.
 *
 * @param iban the IBAN as stored or typed
 */
export function formatIban(iban: string): string {
    return friendlyFormatIBAN(compactIban(iban)) ?? ''
}
