/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Placeholder} from '@/api/generated/schema'

function normal(label: string): string {
    return label.trim().toLowerCase()
}

/** The step of the picker a placeholder stands under: the part of a person's data where there is one, else its category. */
function stepOf(placeholder: Placeholder): string {
    const {path} = placeholder
    return path.length > 2 ? path[1]! : path[0] ?? ''
}

function parentsOf(placeholder: Placeholder): string {
    return placeholder.path.slice(0, -1).join(' › ')
}

function within(placeholder: Placeholder, what: string): Placeholder {
    return what === '' ? placeholder : {...placeholder, label: `${placeholder.label} (${what})`}
}

function distinguished(placeholder: Placeholder, group: readonly Placeholder[]): Placeholder {
    const step = stepOf(placeholder)
    if (group.filter(other => normal(stepOf(other)) === normal(step)).length < 2) return within(placeholder, step)
    const path = parentsOf(placeholder)
    const samePath = group.filter(other => normal(parentsOf(other)) === normal(path))
    if (samePath.length < 2) return within(placeholder, path)
    const number = String(samePath.indexOf(placeholder) + 1)
    return within(placeholder, path === '' ? number : `${path}, ${number}`)
}

/**
 * The placeholders of one template with no label shown for two of them, by the rule the server applies to its
 * catalogue: a label shared by several, whatever its case, gets in parentheses the step of the picker it stands
 * under, every step before its name where that step is shared as well, and a running number where even those are
 * the same. It is applied here once more because the answers of the template's questions are added in the editor;
 * a catalogue without them comes out unchanged. An older key a template may still hold is not offered and keeps
 * the label of the value it stands for, so it is neither changed nor counted.
 *
 * @param placeholders the catalogue and the answers of the template's questions
 * @returns the same placeholders in the same order, each shared label made distinct
 */
export function distinctLabels(placeholders: readonly Placeholder[]): Placeholder[] {
    const groups = new Map<string, Placeholder[]>()
    for (const placeholder of placeholders.filter(candidate => candidate.offered)) {
        const key = normal(placeholder.label)
        groups.set(key, [...groups.get(key) ?? [], placeholder])
    }
    return placeholders.map(placeholder => {
        if (!placeholder.offered) return placeholder
        const group = groups.get(normal(placeholder.label)) ?? []
        return group.length < 2 ? placeholder : distinguished(placeholder, group)
    })
}
