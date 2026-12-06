/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, type WritableComputedRef} from 'vue'
import {StationUserTypeLabels, type RestrictionSelection} from '@/api/types'
import {userTypesOf} from '@/util/stationUserTypes'

/**
 * A fresh, empty restriction selection. Use to initialise a `ref<RestrictionSelection>`
 * before loading persisted restrictions into it.
 */
export function emptyRestriction(): RestrictionSelection {
    return {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: 'AND'}
}

/**
 * Reads one audience as the server sent it into the shape the editor binds.
 *
 * A missing audience is an empty one: a feature that carries two of them answers with both even
 * where neither names anybody, and an absent part means nobody was named rather than nothing was
 * loaded.
 */
export function toRestriction(audience?: Partial<RestrictionSelection> | null): RestrictionSelection {
    return {
        userTypes: audience?.userTypes ?? [],
        groupIds: audience?.groupIds ?? [],
        tagIds: audience?.tagIds ?? [],
        memberIds: audience?.memberIds ?? [],
        mode: audience?.mode ?? 'AND',
    }
}

/**
 * Presents three separate selections - user types, groups and tags - as the single
 * {@link RestrictionSelection} the shared restriction editor speaks, and writes edits back to
 * them.
 *
 * Several features store the three parts as separate fields rather than as one object, so this is
 * the adapter between that storage shape and the editor's. The parts always combine with AND, so
 * that is fixed here rather than being carried by every caller.
 *
 * <p>Individually named members are optional, because most of these editors do not offer them and
 * would otherwise have to invent a fourth list to pass. A caller that leaves them out gets an empty
 * member list, exactly as before; one that passes them keeps whatever was already stored, rather
 * than dropping it the next time somebody saves. The AND/OR mode is optional for the same reason: a
 * caller that leaves it out always reads AND, one that passes it keeps the mode that was picked.
 */
export function toRestrictionSelection(
    userTypes: {value: string[]},
    groupIds: {value: number[]},
    tagIds: {value: number[]},
    memberIds?: {value: number[]},
    mode?: {value: RestrictionSelection['mode']},
): WritableComputedRef<RestrictionSelection> {
    return computed({
        get: (): RestrictionSelection => ({
            userTypes: userTypesOf(userTypes.value),
            groupIds: groupIds.value,
            tagIds: tagIds.value,
            memberIds: memberIds?.value ?? [],
            mode: mode?.value ?? 'AND',
        }),
        set: (value: RestrictionSelection) => {
            userTypes.value = value.userTypes
            groupIds.value = value.groupIds
            tagIds.value = value.tagIds
            if (memberIds) memberIds.value = value.memberIds
            if (mode) mode.value = value.mode
        },
    })
}

/** Something a restriction names by id, as the screen has it loaded. */
interface NamedChoice {
    id: number
    name: string
}

/** What the user types, groups and tags of a restriction are called, each kind on its own. */
export interface RestrictionLabels {
    userTypes: string[]
    groups: string[]
    tags: string[]
}

/**
 * Names the user types, groups and tags of a restriction. A group or tag the screen has not loaded is
 * named by its number.
 */
export function restrictionLabels(
    restriction: Pick<RestrictionSelection, 'userTypes' | 'groupIds' | 'tagIds'>,
    groups: readonly NamedChoice[],
    tags: readonly NamedChoice[],
): RestrictionLabels {
    const nameOf = (choices: readonly NamedChoice[], id: number) => choices.find(choice => choice.id === id)?.name ?? `#${id}`
    return {
        userTypes: restriction.userTypes.map(type => StationUserTypeLabels[type]),
        groups: restriction.groupIds.map(id => nameOf(groups, id)),
        tags: restriction.tagIds.map(id => nameOf(tags, id)),
    }
}

/** The parts of a selection that show who is named, without how they combine. */
type NamedParts = Pick<RestrictionSelection, 'userTypes' | 'groupIds' | 'tagIds' | 'memberIds'>

/**
 * Whether a selection names anybody at all, by member type, group, tag or by name.
 *
 * @param selection the selection
 */
export function namesSomebody(selection: NamedParts): boolean {
    return selection.userTypes.length + selection.groupIds.length + selection.tagIds.length
        + selection.memberIds.length > 0
}

function sortedCopy(values: readonly number[] | undefined): number[] {
    return [...(values ?? [])].sort((a, b) => a - b)
}

/**
 * Who a selection names, each part sorted, so two selections naming the same people in another order
 * compare equal. A missing selection or part names nobody.
 *
 * @param selection the selection, as the server sent it or as an editor holds it
 */
export function normalizedRestriction(selection: Partial<NamedParts> | null | undefined): NamedParts {
    return {
        userTypes: [...(selection?.userTypes ?? [])].sort(),
        groupIds: sortedCopy(selection?.groupIds),
        tagIds: sortedCopy(selection?.tagIds),
        memberIds: sortedCopy(selection?.memberIds),
    }
}

/**
 * Whether two selections name the same people, in any order, and combine them the same way.
 *
 * @param a one selection
 * @param b the other
 */
export function sameRestriction(a: RestrictionSelection, b: RestrictionSelection): boolean {
    return a.mode === b.mode
        && JSON.stringify(normalizedRestriction(a)) === JSON.stringify(normalizedRestriction(b))
}

/** The slice of vue-i18n's translate the audience words need: plain, interpolated and pluralised. */
type Translate = (key: string, arg?: number | Record<string, unknown>) => string

/**
 * An audience as words, the way an appointment names whom it is kept for. Within one kind a member
 * matches any of the named values, so those are joined with "oder"; the kinds themselves combine by
 * the audience's own mode. Individually picked members always grant on their own, whatever the mode,
 * so they join with "oder" and are counted rather than named: whoever resolves names needs a
 * permission the reader of this sentence rarely has. An audience naming nobody gives an empty text.
 *
 * @param restriction the audience
 * @param groups      the station's groups, to name the ones it names
 * @param tags        the station's tags, to name the ones it names
 * @param t           the translator
 */
export function audienceWords(
    restriction: Partial<NamedParts> & {mode?: RestrictionSelection['mode'] | null},
    groups: readonly NamedChoice[],
    tags: readonly NamedChoice[],
    t: Translate,
): string {
    const normalized = normalizedRestriction(restriction)
    const or = t('eventsUpcoming.audienceOr')
    const labels = restrictionLabels(normalized, groups, tags)
    const parts = [labels.userTypes, labels.groups, labels.tags]
        .filter(names => names.length > 0)
        .map(names => names.join(or))

    let audience = parts.join(restriction.mode === 'OR' ? or : t('eventsUpcoming.audienceAnd'))
    if (normalized.memberIds.length > 0) {
        const members = normalized.memberIds.length === 1
            ? t('eventsUpcoming.audienceMemberOne')
            : t('eventsUpcoming.audienceMemberMany', {n: normalized.memberIds.length})
        audience = audience ? audience + or + members : members
    }
    return audience
}
