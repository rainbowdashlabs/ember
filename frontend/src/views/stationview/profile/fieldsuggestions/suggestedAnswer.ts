/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * A suggested or stored answer as the form shows it. Both travel as a JSON document, which wraps a written
 * answer in quotation marks; an answer that is no JSON document is shown as it is.
 *
 * @param sent the answer as the server keeps it, or null where there is none
 * @return the answer as plain text, empty where there is none
 */
export function decodedAnswer(sent: string | null | undefined): string {
    if (sent == null || sent === '') return ''
    try {
        const parsed: unknown = JSON.parse(sent)
        if (parsed == null) return ''
        return typeof parsed === 'string' ? parsed : String(parsed)
    } catch {
        return sent
    }
}
