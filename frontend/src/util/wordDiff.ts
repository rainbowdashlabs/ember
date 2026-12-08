/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** A run of words that stayed, were added or were removed between two texts. */
export interface DiffPart {
    text: string
    kind: 'same' | 'added' | 'removed'
}

function tokens(text: string): string[] {
    return text.split(/(\s+)/).filter(token => token !== '')
}

/**
 * The words of two texts compared, as runs that stayed, were removed from the first or added in the second. Words
 * are compared as written, whitespace runs count as words of their own, so a changed spacing shows too.
 */
export function wordDiff(before: string, after: string): DiffPart[] {
    const a = tokens(before)
    const b = tokens(after)
    const common: number[][] = Array.from({length: a.length + 1}, () => new Array<number>(b.length + 1).fill(0))
    for (let i = a.length - 1; i >= 0; i--) {
        for (let j = b.length - 1; j >= 0; j--) {
            common[i]![j] = a[i] === b[j] ? common[i + 1]![j + 1]! + 1 : Math.max(common[i + 1]![j]!, common[i]![j + 1]!)
        }
    }
    const parts: DiffPart[] = []
    const push = (text: string, kind: DiffPart['kind']) => {
        const last = parts.at(-1)
        if (last?.kind === kind) last.text += text
        else parts.push({text, kind})
    }
    let i = 0
    let j = 0
    while (i < a.length && j < b.length) {
        if (a[i] === b[j]) {
            push(a[i]!, 'same')
            i++
            j++
        } else if (common[i + 1]![j]! >= common[i]![j + 1]!) {
            push(a[i++]!, 'removed')
        } else {
            push(b[j++]!, 'added')
        }
    }
    while (i < a.length) push(a[i++]!, 'removed')
    while (j < b.length) push(b[j++]!, 'added')
    return parts
}

/** The classes a part of a word diff is drawn with: added words green, removed ones red and struck through. */
export function diffPartClass(part: DiffPart): string {
    if (part.kind === 'added') return 'rounded-sm bg-success/20 text-success'
    if (part.kind === 'removed') return 'text-error line-through'
    return ''
}
