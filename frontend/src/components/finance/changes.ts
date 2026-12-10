/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {toValue, type MaybeRefOrGetter} from 'vue'
import {useI18n} from 'vue-i18n'
import {ChangeActorKind, type FinanceChange} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {formatDate, formatDateTime} from '@/util/format'

/** One field of a change: its name, and its value before and after, as shown. */
export interface ChangedField {
    key: string
    name: string
    before: string
    after: string
}

const DAY = /^\d{4}-\d{2}-\d{2}$/

/**
 * How entries of the change log read: the line naming what was changed and what was done, who did it and when, and
 * the fields that changed with their values before and after. When is written in the station's time zone where one
 * is given.
 *
 * @param timezone the station's time zone, the reader's own where left out
 */
export function useChangeText(timezone?: MaybeRefOrGetter<string | null | undefined>) {
    const {t, te} = useI18n()

    function line(entry: FinanceChange): string {
        return t('finance.changes.line', {
            subject: t(`finance.changes.subject.${entry.subject}`),
            label: entry.label,
            action: t(`finance.changes.action.${entry.action}`),
        })
    }

    function byline(entry: FinanceChange): string {
        const when = formatDateTime(entry.happenedAt, toValue(timezone))
        if (entry.actorKind === ChangeActorKind.PARTNER) {
            return t('finance.changes.byPartner', {person: entry.actorName, station: entry.partnerName, when})
        }
        if (entry.actorKind === ChangeActorKind.SYSTEM) return t('finance.changes.bySystem', {when})
        if (!entry.actorName) return when
        return t('finance.changes.by', {person: entry.actorName, when})
    }

    function value(key: string, raw: unknown): string {
        if (raw === null || raw === undefined || raw === '') return t('finance.changes.emptyValue')
        if (key.endsWith('Cents') && typeof raw === 'number') return formatCents(raw)
        if (typeof raw === 'string' && DAY.test(raw)) return formatDate(raw)
        if (typeof raw === 'boolean') return t(raw ? 'common.yes' : 'common.no')
        if (Array.isArray(raw)) return raw.join(', ')
        return String(raw)
    }

    function name(key: string): string {
        return te(`finance.changes.field.${key}`) ? t(`finance.changes.field.${key}`) : key
    }

    /** The fields of an entry: those that changed, or the whole thing as it was where it was removed. */
    function fields(entry: FinanceChange): ChangedField[] {
        const before = (entry.before ?? {}) as Record<string, unknown>
        const after = (entry.after ?? {}) as Record<string, unknown>
        const keys = [...new Set([...Object.keys(before), ...Object.keys(after)])]
        return keys.map(key => ({
            key,
            name: name(key),
            before: key in before ? value(key, before[key]) : '',
            after: key in after ? value(key, after[key]) : '',
        }))
    }

    return {line, byline, fields}
}
