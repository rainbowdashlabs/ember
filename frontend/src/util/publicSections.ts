/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {PublicSection} from '@/api/generated/schema'

/** The translation key of each built-in public page's default name. */
const LABEL_KEYS: Record<PublicSection, string> = {
    [PublicSection.BLOG]: 'publicStation.blog',
    [PublicSection.CALENDAR]: 'publicStation.calendar',
    [PublicSection.KNOWLEDGE_BASE]: 'publicStation.knowledgeBase',
    [PublicSection.RENTAL]: 'publicStation.rental',
    [PublicSection.WAITING_LIST]: 'publicStation.waitlist',
    [PublicSection.SEAL]: 'publicStation.seal.nav',
}

/** The icon each built-in public page carries, the same in the page list and on the public site. */
export const PUBLIC_SECTION_ICONS: Record<PublicSection, [string, string]> = {
    [PublicSection.BLOG]: ['fas', 'newspaper'],
    [PublicSection.CALENDAR]: ['fas', 'calendar-days'],
    [PublicSection.KNOWLEDGE_BASE]: ['fas', 'book-open'],
    [PublicSection.RENTAL]: ['fas', 'store'],
    [PublicSection.WAITING_LIST]: ['fas', 'clipboard-list'],
    [PublicSection.SEAL]: ['fas', 'shield-halved'],
}

/** The address of each built-in public page below the organisation's public base path. */
export const PUBLIC_SECTION_PATHS: Record<PublicSection, string> = {
    [PublicSection.BLOG]: '/blog',
    [PublicSection.CALENDAR]: '/calendar',
    [PublicSection.KNOWLEDGE_BASE]: '/knowledge',
    [PublicSection.RENTAL]: '/rental',
    [PublicSection.WAITING_LIST]: '/waitlist',
    [PublicSection.SEAL]: '/seal',
}

/**
 * The name a built-in public page shows: the one the organisation gave it, or its default.
 *
 * @param section the built-in page
 * @param title   the organisation's own name for it, if any
 * @param t       the translate function
 */
export function publicSectionName(
    section: PublicSection, title: string | null | undefined, t: (key: string) => string): string {
    return title && title.trim() ? title : t(LABEL_KEYS[section])
}
