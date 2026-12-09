/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
const SIMILARITY = 0.9
const FUZZY_MIN_LENGTH = 5
const PIECE_SEPARATOR = /\n/
const NOT_A_WORD = /[^\p{L}\p{N}]+/gu

/** Lower case, every run of characters other than letters and digits one space. */
export function normalized(text: string): string {
    return text.toLowerCase().replace(NOT_A_WORD, ' ').trim()
}

/** The pieces of the fields given, in order: trimmed, empty ones left out. */
export function enumerationPieces(lines: readonly string[]): string[] {
    return lines.flatMap(line => line.split(PIECE_SEPARATOR)).filter(piece => normalized(piece) !== '').map(piece => piece.trim())
}

/** The Jaro-Winkler similarity of two texts, from 0 (nothing alike) to 1 (equal). */
export function jaroWinkler(a: string, b: string): number {
    if (a === b) return 1
    if (a.length === 0 || b.length === 0) return 0
    const range = Math.max(0, Math.floor(Math.max(a.length, b.length) / 2) - 1)
    const aMatched = new Array<boolean>(a.length).fill(false)
    const bMatched = new Array<boolean>(b.length).fill(false)
    let matches = 0
    for (let i = 0; i < a.length; i++) {
        for (let j = Math.max(0, i - range); j < Math.min(b.length, i + range + 1); j++) {
            if (bMatched[j] || a[i] !== b[j]) continue
            aMatched[i] = true
            bMatched[j] = true
            matches++
            break
        }
    }
    if (matches === 0) return 0
    let transpositions = 0
    for (let i = 0, j = 0; i < a.length; i++) {
        if (!aMatched[i]) continue
        while (!bMatched[j]) j++
        if (a[i] !== b[j]) transpositions++
        j++
    }
    const jaro = (matches / a.length + matches / b.length + (matches - transpositions / 2) / matches) / 3
    let prefix = 0
    while (prefix < Math.min(4, a.length, b.length) && a[prefix] === b[prefix]) prefix++
    return jaro + prefix * 0.1 * (1 - jaro)
}

/** Where the answer starts in the piece, both normalized, or -1. */
export function findAnswer(answer: string, piece: string): number {
    if (answer === '') return -1
    for (let at = piece.indexOf(answer); at >= 0; at = piece.indexOf(answer, at + 1)) {
        if (at === 0 || piece[at - 1] === ' ') return at
    }
    if (answer.length < FUZZY_MIN_LENGTH) return -1
    const size = answer.split(' ').length
    const words = piece.split(' ')
    let offset = 0
    for (let start = 0; start + size <= words.length; start++) {
        if (jaroWinkler(answer, words.slice(start, start + size).join(' ')) >= SIMILARITY) return offset
        offset += (words[start] ?? '').length + 1
    }
    return -1
}

interface Hit {piece: number; position: number; answer: number}

/** Per piece of an enumeration answer: its text, whether it was read, and the accepted answers it names. */
export interface EnumerationPiece {text: string; read: boolean; named: number[]}

/**
 * Which accepted answers the filled fields of an enumeration answer name, a field being one piece. A piece may name
 * several answers. It names an answer it holds from the start of a word,
 * without regard to case and punctuation, or one a run of its words comes close to by Jaro-Winkler similarity. Only as
 * many pieces as items are expected are read, and every answer counts once, wherever it stands. The server grades with
 * the same rules.
 */
export function matchEnumeration(answers: readonly string[], lines: readonly string[], expected: number): EnumerationPiece[] {
    const accepted = answers.map(normalized)
    const pieces = enumerationPieces(lines)
    const hits: Hit[] = []
    pieces.forEach((piece, index) => {
        if (index >= expected) return
        const text = normalized(piece)
        accepted.forEach((answer, answerIndex) => {
            const position = findAnswer(answer, text)
            if (position >= 0) hits.push({piece: index, position, answer: answerIndex})
        })
    })
    hits.sort((a, b) => a.piece - b.piece || a.position - b.position)
    const result: EnumerationPiece[] = pieces.map((text, index) => ({text, read: index < expected, named: []}))
    const used = new Set<number>()
    for (const hit of hits) {
        if (used.has(hit.answer)) continue
        used.add(hit.answer)
        result[hit.piece]?.named.push(hit.answer)
    }
    return result
}

/** Whether every expected answer is named and all of them in the order of the accepted answers, which earns the points for the order. */
export function enumerationInOrder(pieces: readonly EnumerationPiece[], expected: number): boolean {
    const order = pieces.flatMap(piece => piece.named)
    return order.length > 0 && order.length >= expected && order.every((answer, index) => index === 0 || answer >= (order[index - 1] ?? 0))
}

/** The points an enumeration adds for the right order: its own or one, and none where the order does not count. */
export function orderBonusOf(config: Record<string, unknown>): number {
    if (config.orderedRequired !== true) return 0
    const points = Number(config.orderPoints)
    return points > 0 ? points : 1
}
