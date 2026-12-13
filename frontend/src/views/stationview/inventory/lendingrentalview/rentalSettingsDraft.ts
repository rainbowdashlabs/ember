/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {RentalSettings, SettingsChange} from '@/api/generated/schema'
import {centsOf} from '@/util/price'

/** Who hears of a new guest request: the station's lending managers, or members chosen by name. */
export type RentalNotify = 'managers' | 'members'

/** The settings of the public rental as the page edits them. */
export interface RentalSettingsDraft {
    enabled: boolean
    termsText: string
    privacyLink: string
    noticeDays: number
    longestDays: number
    horizonMonths: number
    defaultMaxPerRequest: number
    /** Empty for the instance's period. */
    guestRetentionDays: number | null
    /** The most deposit one request asks, in euros; empty for no cap. */
    depositCap: number | undefined
    notify: RentalNotify
    notifyMemberIds: string[]
    embedOrigins: string[]
}

export function rentalSettingsDraftOf(settings: RentalSettings): RentalSettingsDraft {
    return {
        enabled: settings.enabled,
        termsText: settings.termsText,
        privacyLink: settings.privacyLink ?? '',
        noticeDays: settings.noticeDays,
        longestDays: settings.longestDays,
        horizonMonths: settings.horizonMonths,
        defaultMaxPerRequest: settings.defaultMaxPerRequest,
        guestRetentionDays: settings.guestRetentionDays,
        depositCap: settings.depositCapCents == null ? undefined : settings.depositCapCents / 100,
        notify: settings.notifyMemberIds.length > 0 ? 'members' : 'managers',
        notifyMemberIds: settings.notifyMemberIds.map(String),
        embedOrigins: [...settings.embedOrigins],
    }
}

/**
 * Every setting as the server takes it, since saving replaces them all. Choosing the managers sends no members,
 * and an origin is sent without the slash a copied address ends with.
 */
export function rentalSettingsChangeOf(draft: RentalSettingsDraft): SettingsChange {
    return {
        enabled: draft.enabled,
        termsText: draft.termsText.trim(),
        privacyLink: draft.privacyLink.trim() || null,
        noticeDays: draft.noticeDays,
        longestDays: draft.longestDays,
        horizonMonths: draft.horizonMonths,
        defaultMaxPerRequest: draft.defaultMaxPerRequest,
        guestRetentionDays: draft.guestRetentionDays,
        depositCapCents: centsOf(draft.depositCap),
        notifyMemberIds: draft.notify === 'members' ? draft.notifyMemberIds.map(Number) : [],
        embedOrigins: draft.embedOrigins.map(origin => origin.trim().replace(/\/+$/, '')).filter(Boolean),
    }
}

/** The most sites the server keeps for one station. */
export const MAX_EMBED_ORIGINS = 20

/**
 * Whether an origin is one the server takes: https, a host with a dot, a port from 1 to 65535 where one is given,
 * a wildcard only below two labels.
 */
export function isEmbedOrigin(origin: string): boolean {
    const normal = origin.trim().replace(/\/+$/, '').toLowerCase()
    const match = /^https:\/\/(\*\.)?[a-z0-9-]+(\.[a-z0-9-]+)+(?::(\d{1,5}))?$/.exec(normal)
    if (!match) return false
    if (/^https:\/\/\*\.[a-z0-9-]+(:\d{1,5})?$/.test(normal)) return false
    const port = match[3] == null ? null : Number(match[3])
    return port == null || (port >= 1 && port <= 65_535)
}

/** Whether the server takes the sites as listed: every filled row an origin, and no more than it keeps. */
export function embedOriginsFit(origins: readonly string[]): boolean {
    const filled = origins.filter(origin => origin.trim() !== '')
    return filled.length <= MAX_EMBED_ORIGINS && filled.every(isEmbedOrigin)
}

/** What a frame of the rental posts to the page around it whenever its height changes. */
export const RENTAL_EMBED_HEIGHT_MESSAGE = 'ember-rental-height'

/**
 * The snippet a site puts where the catalog should appear: the frame, and a script that takes the frame's height
 * only from that frame of this instance, and only as a finite number.
 *
 * @param origin     this instance, as the site will reach it
 * @param stationUid the station whose catalog the frame shows
 * @param title      what a screen reader announces for the frame
 */
export function embedSnippet(origin: string, stationUid: string, title: string): string {
    const frameId = 'ember-rental'
    return [
        `<iframe id="${frameId}" src="${origin}/embed/org/${stationUid}/rental" title="${title.replace(/"/g, '&quot;')}" style="width:100%;border:0;min-height:600px" loading="lazy"></iframe>`,
        '<script>',
        'window.addEventListener("message", function (event) {',
        `  var frame = document.getElementById("${frameId}");`,
        `  if (!frame || event.origin !== "${origin}" || event.source !== frame.contentWindow) return;`,
        `  if (!event.data || event.data.type !== "${RENTAL_EMBED_HEIGHT_MESSAGE}") return;`,
        '  var height = Number(event.data.height);',
        '  if (Number.isFinite(height) && height > 0) frame.style.height = height + "px";',
        '});',
        '</script>',
    ].join('\n')
}
