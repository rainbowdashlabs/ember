/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * Euro amounts as the finances keep and show them. The server counts whole cents, so nothing here
 * ever holds a fraction of a cent: an amount is shown from cents and read back into cents, and the
 * reading works on the digits as text rather than through a floating point number.
 *
 * <p>Amounts are written the German way, `1.234,56 €`, with a non-breaking space before the sign so
 * the sign never wraps onto a line of its own.
 */
const EURO = new Intl.NumberFormat('de-DE', {style: 'currency', currency: 'EUR'})

/**
 * An amount of cents as euros, `1.234,56 €`.
 *
 * @param cents the amount in whole cents, below zero for money going out
 */
export function formatCents(cents: number): string {
    return EURO.format(cents / 100)
}

/** Thousands written with full stops and no comma, `1.234` or `12.345.678`. */
const GROUPED_THOUSANDS = /^\d{1,3}(\.\d{3})+$/

/**
 * Reads an amount of euros as typed into cents, or `null` for anything that is not one.
 *
 * <p>The German way is read first: a comma separates the cents and full stops group the thousands.
 * Without a comma, a full stop followed by exactly three digits groups thousands as well, so
 * `1.234` is one thousand two hundred and thirty-four euros; any other full stop separates the
 * cents, so `12.5` is twelve euros fifty. A euro sign and spaces are ignored, a minus in front is
 * kept, and more than two digits of cents are refused rather than rounded.
 *
 * @param text the amount as typed
 */
export function parseEuro(text: string): number | null {
    let written = text.replace(/[\s\u00a0\u20ac]/g, '')
    const negative = written.startsWith('-')
    if (negative) written = written.slice(1)
    if (written === '') return null

    let whole: string
    let fraction: string
    if (written.includes(',')) {
        [whole = '', fraction = ''] = splitOnce(written, ',')
        if (whole.includes('.') && !GROUPED_THOUSANDS.test(whole)) return null
        whole = whole.replace(/\./g, '')
    } else if (GROUPED_THOUSANDS.test(written)) {
        whole = written.replace(/\./g, '')
        fraction = ''
    } else {
        [whole = '', fraction = ''] = splitOnce(written, '.')
    }

    if (!/^\d*$/.test(whole) || !/^\d{0,2}$/.test(fraction) || whole + fraction === '') return null
    const cents = Number(whole || '0') * 100 + Number(fraction.padEnd(2, '0'))
    return negative ? -cents : cents
}

function splitOnce(text: string, separator: string): [string, string] {
    const at = text.indexOf(separator)
    return at < 0 ? [text, ''] : [text.slice(0, at), text.slice(at + 1)]
}

/**
 * An amount of cents as it is put back into an input, `1234,56`: without grouping or sign, so it
 * reads back exactly as it was.
 *
 * @param cents the amount in whole cents
 */
export function centsAsInput(cents: number): string {
    const sign = cents < 0 ? '-' : ''
    const absolute = Math.abs(cents)
    return `${sign}${Math.floor(absolute / 100)},${String(absolute % 100).padStart(2, '0')}`
}

/**
 * An amount as lists show it: with the open rest behind it while it is partly paid, such as `60,00 € (offen 30,00 €)`.
 *
 * @param t           the translation
 * @param amountCents what is owed in full
 * @param paidCents   what was paid on it so far, zero where nothing is owed any more
 * @return the amount, with the open rest while partly paid
 */
export function amountWithOpenRest(t: (key: string, named?: Record<string, unknown>) => string, amountCents: number, paidCents: number): string {
    if (paidCents <= 0 || paidCents >= amountCents) return formatCents(amountCents)
    return t('finance.payment.amountOpen', {amount: formatCents(amountCents), open: formatCents(amountCents - paidCents)})
}
