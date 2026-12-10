/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
const isClient = typeof window !== 'undefined'

const CONSENT_KEY = 'storage_consent'
const SCOPES_KEY = 'storage_scopes'
const CONSENT_VERSION_KEY = 'consent_version'
const PRIVACY_VERSION_KEY = 'privacy_version'
const TOS_VERSION_KEY = 'tos_version'

export type StorageConsent = 'accepted' | 'denied'

/**
 * How badly a stored value is needed. The technically required ones come with the consent to
 * storage itself; the other two are granted separately and can be withdrawn again.
 */
export const StorageNecessity = {
    REQUIRED: 'REQUIRED',
    FUNCTIONAL: 'FUNCTIONAL',
    COMFORT: 'COMFORT',
} as const

export type StorageNecessityName = (typeof StorageNecessity)[keyof typeof StorageNecessity]

/** The two levels a member decides on. Required storage is not among them. */
export const OPTIONAL_NECESSITIES: StorageNecessityName[] = [
    StorageNecessity.FUNCTIONAL,
    StorageNecessity.COMFORT,
]

/**
 * What every value the application stores is needed for.
 *
 * This is the runtime half of the disclosure the privacy policy carries; the published half is
 * generated from {@code browser_storage.json}. `lint-browser-storage` compares the two, so a key
 * that is missing here, missing there, or filed under a different necessity fails the build.
 */
const NECESSITY: Record<string, StorageNecessityName> = {
    storage_consent: StorageNecessity.REQUIRED,
    storage_scopes: StorageNecessity.REQUIRED,
    consent_version: StorageNecessity.REQUIRED,
    privacy_version: StorageNecessity.REQUIRED,
    tos_version: StorageNecessity.REQUIRED,
    ember_last_activity: StorageNecessity.REQUIRED,
    station_id: StorageNecessity.REQUIRED,
    cluster_id: StorageNecessity.REQUIRED,
    tab_station_id: StorageNecessity.REQUIRED,
    tab_cluster_id: StorageNecessity.REQUIRED,
    instance_theme: StorageNecessity.FUNCTIONAL,
    instance_feel: StorageNecessity.FUNCTIONAL,
    theme_name: StorageNecessity.COMFORT,
    dark_mode: StorageNecessity.COMFORT,
    feel: StorageNecessity.COMFORT,
    theme: StorageNecessity.COMFORT,
    sidebar_collapsed: StorageNecessity.COMFORT,
    sidebar_subgroups: StorageNecessity.COMFORT,
    landing_area: StorageNecessity.COMFORT,
    'eventsUpcoming.viewMode': StorageNecessity.COMFORT,
    'adminStations.viewMode': StorageNecessity.COMFORT,
    'stationPages.filesPerPage': StorageNecessity.COMFORT,
    'ember.feedPreset': StorageNecessity.COMFORT,
    'quizCatalog.showAnswers': StorageNecessity.COMFORT,
    'quizGeneration.shapes': StorageNecessity.COMFORT,
    'quizLink.attempts': StorageNecessity.REQUIRED,
    'liveQuiz.participants': StorageNecessity.REQUIRED,
    'inv-members-show-name': StorageNecessity.COMFORT,
    'inv-members-show-size': StorageNecessity.COMFORT,
    'inv-members-show-internal-id': StorageNecessity.COMFORT,
    table_columns: StorageNecessity.COMFORT,
    document_groups: StorageNecessity.COMFORT,
    page_drafts: StorageNecessity.FUNCTIONAL,
    form_drafts: StorageNecessity.FUNCTIONAL,
    rental_lists: StorageNecessity.FUNCTIONAL,
    creation_wizard_drafts: StorageNecessity.FUNCTIONAL,
    push_endpoint: StorageNecessity.FUNCTIONAL,
}

/**
 * The cookies the server sets, disclosed beside the stored values.
 *
 * The page writes none of them and can read only `ember_csrf`, so nothing here is enforced at
 * runtime: the map is the frontend's half of the cookie disclosure, which `lint-browser-storage`
 * holds against the cookie entries of {@code browser_storage.json} the same way it holds
 * {@link NECESSITY} against the stored ones.
 */
export const COOKIE_NECESSITY: Record<string, StorageNecessityName> = {
    ember_session: StorageNecessity.REQUIRED,
    ember_csrf: StorageNecessity.REQUIRED,
    ember_2fa_trust: StorageNecessity.REQUIRED,
}

export interface StoredLegalVersions {
    consent?: string | null
    privacy?: string | null
    tos?: string | null
}

export function getConsent(): StorageConsent | null {
    if (!isClient) return null
    const value = localStorage.getItem(CONSENT_KEY)
    if (value === 'accepted' || value === 'denied') return value
    return null
}

/**
 * The optional levels the member has allowed. Required storage is always part of an accepted
 * consent and therefore not listed.
 *
 * A consent given before the levels existed covered the whole disclosure, so it counts as all of
 * them until the member says otherwise.
 */
export function getGrantedScopes(): StorageNecessityName[] {
    if (!isClient) return []
    const raw = localStorage.getItem(SCOPES_KEY)
    if (raw === null) return isStorageAccepted() ? [...OPTIONAL_NECESSITIES] : []
    return raw.split(',').filter((scope): scope is StorageNecessityName =>
        OPTIONAL_NECESSITIES.includes(scope as StorageNecessityName))
}

/**
 * Records the decision and drops whatever a withdrawn level had left behind.
 *
 * @param scopes the optional levels that stay allowed
 */
export function setGrantedScopes(scopes: StorageNecessityName[]): void {
    if (!isClient) return
    const granted = OPTIONAL_NECESSITIES.filter(scope => scopes.includes(scope))
    localStorage.setItem(SCOPES_KEY, granted.join(','))
    for (const scope of OPTIONAL_NECESSITIES) {
        if (granted.includes(scope)) continue
        for (const [key, necessity] of Object.entries(NECESSITY)) {
            if (necessity === scope) localStorage.removeItem(key)
        }
    }
}

export function acceptStorage(versions?: StoredLegalVersions, scopes?: StorageNecessityName[]): void {
    if (!isClient) return
    localStorage.setItem(CONSENT_KEY, 'accepted')
    if (scopes) setGrantedScopes(scopes)
    if (versions?.consent) localStorage.setItem(CONSENT_VERSION_KEY, versions.consent)
    if (versions?.privacy) localStorage.setItem(PRIVACY_VERSION_KEY, versions.privacy)
    if (versions?.tos) localStorage.setItem(TOS_VERSION_KEY, versions.tos)
}

export function getStoredLegalVersions(): StoredLegalVersions {
    if (!isClient) return {}
    return {
        consent: localStorage.getItem(CONSENT_VERSION_KEY),
        privacy: localStorage.getItem(PRIVACY_VERSION_KEY),
        tos: localStorage.getItem(TOS_VERSION_KEY),
    }
}

export function getConsentVersion(): string | null {
    if (!isClient) return null
    return localStorage.getItem(CONSENT_VERSION_KEY)
}

export function denyStorage(): void {
    if (!isClient) return
    clearStoredData()
    setGrantedScopes([])
    localStorage.setItem(CONSENT_KEY, 'denied')
}

export function isStorageAccepted(): boolean {
    return getConsent() === 'accepted'
}

export function isStorageDenied(): boolean {
    return getConsent() === 'denied'
}

/**
 * Whether a value may be written. Required values are what the application cannot work without,
 * such as the station somebody is acting for, so they are written whatever the visitor answered or
 * before they answered at all: holding them back left a member who had not been asked yet unable to
 * stay in their station. The other levels need consent and their level to be allowed. A key that is
 * not declared is never written.
 */
export function isStorageAllowed(key: string): boolean {
    const necessity = NECESSITY[key]
    if (necessity === undefined) return false
    if (necessity === StorageNecessity.REQUIRED) return true
    if (!isStorageAccepted()) return false
    return getGrantedScopes().includes(necessity)
}

/**
 * Stores a value where it is allowed. A browser that blocks site data throws on any access to its storage;
 * the value is then not kept, as if storage had not been allowed.
 */
export function setItem(key: string, value: string): void {
    if (!isClient) return
    try {
        if (isStorageAllowed(key)) localStorage.setItem(key, value)
    } catch {
        return
    }
}

/** Reads a stored value, or `null` where nothing is stored or the browser blocks site data. */
export function getItem(key: string): string | null {
    if (!isClient) return null
    try {
        return localStorage.getItem(key)
    } catch {
        return null
    }
}

/** Removes a stored value, doing nothing where the browser blocks site data. */
export function removeItem(key: string): void {
    if (!isClient) return
    try {
        localStorage.removeItem(key)
    } catch {
        return
    }
}

/**
 * Stores a value for this tab only, where it is allowed. The tab's session storage is not shared with
 * other tabs and is gone when the tab is closed. A browser that blocks site data keeps nothing.
 */
export function setTabItem(key: string, value: string): void {
    if (!isClient) return
    try {
        if (isStorageAllowed(key)) sessionStorage.setItem(key, value)
    } catch {
        return
    }
}

/** Reads a value stored for this tab, or `null` where nothing is stored or the browser blocks site data. */
export function getTabItem(key: string): string | null {
    if (!isClient) return null
    try {
        return sessionStorage.getItem(key)
    } catch {
        return null
    }
}

/** Removes a value stored for this tab, doing nothing where the browser blocks site data. */
export function removeTabItem(key: string): void {
    if (!isClient) return
    try {
        sessionStorage.removeItem(key)
    } catch {
        return
    }
}

export function clearStoredData(): void {
    if (!isClient) return
    localStorage.removeItem('station_id')
    localStorage.removeItem('cluster_id')
    removeTabItem('tab_station_id')
    removeTabItem('tab_cluster_id')
    localStorage.removeItem(CONSENT_VERSION_KEY)
    localStorage.removeItem(PRIVACY_VERSION_KEY)
    localStorage.removeItem(TOS_VERSION_KEY)
}
