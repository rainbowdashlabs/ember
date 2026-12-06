/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import versions from '@/federation_versions.json'
import { CapabilityType, type FederationContract, type FederationPartner } from '@/api/generated/schema'

const versionMap: Record<string, string> = Object.assign(
    {},
    ...Object.values(versions as Record<string, Record<string, string>>),
)

/**
 * Resolves a protocol hash to the first Ember release that shipped it. This is the protocol
 * version, not the release an instance runs: an unchanged protocol keeps the release it first
 * appeared in. A hash this build does not know (a newer partner) falls back to its prefix.
 */
export function resolveFederationVersion(hash: string): string {
    return versionMap[hash] ?? hash.substring(0, 8)
}

/** The federated features in the order every federation screen lists them. */
export const CAPABILITY_ORDER: readonly CapabilityType[] = [
    CapabilityType.KB_SHARE,
    CapabilityType.QUIZ_SHARE,
    CapabilityType.PROTOCOL_SHARE,
    CapabilityType.EVENT_SHARE,
    CapabilityType.BOARD_SHARE,
    CapabilityType.NEWS_SHARE,
    CapabilityType.INVENTORY_LEND,
    CapabilityType.FINANCE_SHARE,
]

/** The display name of every federated feature. */
export function capabilityLabels(t: (key: string) => string): Record<CapabilityType, string> {
    return {
        KB_SHARE: t('federation.cap.kb'),
        QUIZ_SHARE: t('federation.cap.quiz'),
        PROTOCOL_SHARE: t('federation.cap.protocol'),
        EVENT_SHARE: t('federation.cap.event'),
        BOARD_SHARE: t('federation.cap.board'),
        NEWS_SHARE: t('federation.cap.news'),
        INVENTORY_LEND: t('federation.cap.inventory'),
        FINANCE_SHARE: t('federation.cap.finance'),
    }
}

/** One protocol part with the version a partner presented and the version of this instance. */
export interface ProtocolVersionRow {
    key: string
    capability: CapabilityType | null
    partner: string | null
    local: string | null
    matches: boolean
}

/**
 * Lists the core protocol and every federated feature with the partner's and this instance's
 * protocol version side by side, so a mismatch shows per part.
 */
export function protocolVersionRows(
    local: FederationContract | null,
    partner: FederationContract,
): ProtocolVersionRow[] {
    const row = (key: string, capability: CapabilityType | null, partnerHash?: string, localHash?: string) => ({
        key,
        capability,
        partner: partnerHash ? resolveFederationVersion(partnerHash) : null,
        local: localHash ? resolveFederationVersion(localHash) : null,
        matches: !!partnerHash && partnerHash === localHash,
    })
    return [
        row('CORE', null, partner.core, local?.core),
        ...CAPABILITY_ORDER.map(cap => row(cap, cap, partner.features[cap], local?.features[cap])),
    ]
}

export type PartnerCompatibility = 'compatible' | 'unknown' | 'incompatible' | 'partial'

export function partnerCompatibility(
    local: FederationContract | null,
    partner: FederationPartner,
): PartnerCompatibility {
    if (!partner.remoteHost || !local) return 'compatible'
    if (!partner.federationContract) return 'unknown'
    if (partner.federationContract.core !== local.core) return 'incompatible'
    const mismatch = Object.keys(local.features).some(
        capability => partner.federationContract!.features[capability] !== local.features[capability],
    )
    return mismatch ? 'partial' : 'compatible'
}

export function featureCompatible(
    local: FederationContract | null,
    partner: FederationPartner,
    capability: string,
): boolean {
    switch (partnerCompatibility(local, partner)) {
        case 'compatible':
            return true
        case 'partial':
            return partner.federationContract!.features[capability] === local!.features[capability]
        default:
            return false
    }
}
