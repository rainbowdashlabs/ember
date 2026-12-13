/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {createCrudResource} from './crud'
import {catalogParams, type CatalogWindow} from './lendingCatalogEndpoints'
import {LendingAudience} from './generated/schema'
import type {
    LoanDeposit,
    Settlement,
    KindOffers,
    AvailableItemDetail,
    OfferProduct,
    OfferSummary,
    ShareChange,
    ShareLevel,
    components,
    CreateBlockRequest,
    CreateLendingRequest,
    EnrichedMessage,
    BlockListing,
    InventoryBlock,
    ItemAssignment,
    LendingCalendar,
    LendingMessage,
    LendingRequestDetail,
    LendingRequestResponse,
    LentOutItem,
    LoanAgreementResponse,
    LoanAgreementView,
    LoanDocument,
    LoanPiece,
    PieceCheck,
    SetShareRequest,
    ShareDetail,
    ShareSetting,
} from './generated/schema'

type Schemas = components['schemas']

export type LendingEmptyReasonName = Schemas['EmptyReason']

/**
 * Why a browse answer came back empty. It names the situation and never the gear: which
 * inventories a partner holds back is that partner's business.
 */
export const LendingEmptyReason = {
    NOTHING_SHARED: 'NOTHING_SHARED',
    NOTHING_FREE: 'NOTHING_FREE',
} as const satisfies Record<LendingEmptyReasonName, LendingEmptyReasonName>

/** Which of the three levels a sharing row speaks at. The narrowest one that exists decides. */
export type ShareTarget = 'inventory' | 'art' | 'item'

export async function getLentOutByInventory(inventoryId: number): Promise<LentOutItem[]> {
    const res = await client.get<LentOutItem[]>(`/lending/inventory/${inventoryId}/lent-out`)
    return res.data
}

/** How the offer is read: at which level, and as whom. */
export interface OfferReading {
    audience?: LendingAudience
    /** The partnership to read the partner offer through. */
    partnerId?: number
    /** Whether the offer of the members or the public is read as they see it. */
    viewAs?: boolean
}

/** The station's own offer at one level, product by product; read as its borrowers see it where asked. */
export async function getOffer(reading: OfferReading = {}): Promise<OfferProduct[]> {
    const params: Record<string, string> = {audience: reading.audience ?? LendingAudience.PARTNERS}
    if (reading.partnerId != null) params.partnerId = String(reading.partnerId)
    if (reading.viewAs) params.viewAs = 'true'
    const res = await client.get<OfferProduct[]>('/lending/offer', {params})
    return res.data
}

/** How many products the station offers, and how many lack a text or a photo. */
export async function getOfferSummary(): Promise<OfferSummary> {
    const res = await client.get<OfferSummary>('/lending/offer/summary')
    return res.data
}

/** The station's products, the requests for its gear and its block periods from one day to another. */
export async function getCalendar(from: string, to: string): Promise<LendingCalendar> {
    const res = await client.get<LendingCalendar>('/lending/calendar', {params: {from, to}})
    return res.data
}

/** What lending partners have free per kind over some days, today's when none are given. */
export async function listKindOffers(window?: CatalogWindow): Promise<KindOffers> {
    const res = await client.get<KindOffers>('/federated/lending/kinds', {params: catalogParams(window)})
    return res.data
}

/**
 * What one row of the station's whole offer shows, in the shape a single screen reads.
 *
 * <p>A row existing at all is what "shared" means: it shows somebody has decided about this thing,
 * and the grant then shows which way. Reading the overview and reading one thing therefore give the
 * same answer instead of two that could drift.
 */
export function settingOf(detail: ShareDetail): ShareSetting {
    return {
        shared: true,
        grant: detail.share.shareGrant,
        scope: detail.share.shareScope,
        partnerIds: detail.partners.map(partner => partner.partnerId),
        groups: detail.groups,
    }
}

/** Every rule of the station's offer at one level. */
export async function listShares(audience: LendingAudience = LendingAudience.PARTNERS): Promise<ShareDetail[]> {
    const res = await client.get<ShareDetail[]>('/lending/shares', {params: {audience}})
    return res.data
}

/**
 * What is currently decided about one inventory, one kind or one piece. The three levels answer the
 * same shape, so the level travels as an argument rather than splitting into three near-identical
 * calls that every caller would then have to choose between.
 */
export async function getShare(target: ShareTarget, id: number, audience: LendingAudience = LendingAudience.PARTNERS): Promise<ShareSetting> {
    const res = await client.get<ShareSetting>(`/lending/shares/${target}/${id}`, {params: {audience}})
    return res.data
}

export async function setShare(
    target: ShareTarget, id: number, payload: SetShareRequest, audience: LendingAudience = LendingAudience.PARTNERS,
): Promise<ShareSetting> {
    const res = await client.put<ShareSetting>(`/lending/shares/${target}/${id}`, payload, {params: {audience}})
    return res.data
}

export async function removeShare(target: ShareTarget, id: number, audience: LendingAudience = LendingAudience.PARTNERS): Promise<void> {
    await client.delete(`/lending/shares/${target}/${id}`, {params: {audience}})
}

/** The level a share target is written at in a bulk change. */
export const SHARE_LEVEL_OF: Readonly<Record<ShareTarget, ShareLevel>> = {inventory: 'INVENTORY', art: 'ART', item: 'ITEM'}

/** Several offer changes in one call: all are saved, or none where one is refused. A change without a grant removes the setting. */
export async function setSharesInBulk(changes: ShareChange[], audience: LendingAudience = LendingAudience.PARTNERS): Promise<void> {
    await client.put('/lending/shares/bulk', {changes}, {params: {audience}})
}

const requests = createCrudResource<
    LendingRequestResponse,
    CreateLendingRequest,
    CreateLendingRequest,
    LendingRequestDetail
>('/lending/requests')

const blocks = createCrudResource<InventoryBlock, CreateBlockRequest>('/lending/blocks')

export const listRequests = requests.list
export const createRequest = requests.create
export const getRequest = requests.get

export async function approveRequest(id: number): Promise<LendingRequestResponse> {
    const res = await client.post<LendingRequestResponse>(`/lending/requests/${id}/approve`)
    return res.data
}

export async function declineRequest(id: number, reason?: string): Promise<LendingRequestResponse> {
    const res = await client.post<LendingRequestResponse>(`/lending/requests/${id}/decline`, {reason: reason || ''})
    return res.data
}

export async function markLent(id: number): Promise<LendingRequestResponse> {
    const res = await client.post<LendingRequestResponse>(`/lending/requests/${id}/lent`)
    return res.data
}

/** The rental agreement of a guest loan with the borrower's signature once given, or null where it has none. */
export async function getLoanAgreement(id: number): Promise<LoanAgreementView | null> {
    return (await client.get<LoanAgreementResponse>(`/lending/requests/${id}/agreement`)).data.agreement
}

/** Draws the rental agreement of a guest loan again from the station's template, while it is unsigned. */
export async function redrawLoanAgreement(id: number): Promise<LoanDocument> {
    return (await client.post<LoanDocument>(`/lending/requests/${id}/agreement`)).data
}

/** A document of a loan as a file, sealed with its signatures once signed. */
export function loanPaperworkFileUrl(id: number, documentId: number): string {
    return `/lending/requests/${id}/paperwork/${documentId}/file`
}

export async function closeRequest(id: number): Promise<LendingRequestResponse> {
    const res = await client.post<LendingRequestResponse>(`/lending/requests/${id}/close`)
    return res.data
}

export async function getAvailableItems(requestId: number): Promise<AvailableItemDetail[]> {
    const res = await client.get<AvailableItemDetail[]>(`/lending/requests/${requestId}/available-items`)
    return res.data
}

export async function assignItems(requestId: number, items: ItemAssignment[]): Promise<void> {
    await client.post(`/lending/requests/${requestId}/assign-items`, {items})
}

/** The pieces a loan of this station holds, to check back one by one. */
export async function getReturnPieces(requestId: number): Promise<LoanPiece[]> {
    const res = await client.get<LoanPiece[]>(`/lending/requests/${requestId}/return-check`)
    return res.data
}

/** Takes the gear of a loan back with how each piece came back. */
export async function checkReturn(requestId: number, pieces: PieceCheck[]): Promise<void> {
    await client.post(`/lending/requests/${requestId}/return-check`, {pieces})
}

/** Reminds the borrowing station of gear past its last day. */
export async function remind(requestId: number): Promise<void> {
    await client.post(`/lending/requests/${requestId}/remind`)
}

export async function getMessages(requestId: number): Promise<EnrichedMessage[]> {
    const res = await client.get<EnrichedMessage[]>(`/lending/requests/${requestId}/messages`)
    return res.data
}

export async function sendMessage(requestId: number, message: string): Promise<LendingMessage> {
    const res = await client.post<LendingMessage>(`/lending/requests/${requestId}/messages`, {message})
    return res.data
}

/** The station's blocks, each with what it holds back, its chosen pieces and, for a number, the stock now. */
export async function listBlocks(): Promise<BlockListing[]> {
    const res = await client.get<BlockListing[]>('/lending/blocks')
    return res.data
}

export const createBlock = blocks.create
export const deleteBlock = blocks.remove

/**
 * Records that the deposit of an agreed or handed out loan was taken in, or that it was not.
 *
 * @param requestId the loan
 * @param received  whether it was taken in
 * @returns the deposit as it stands now
 */
export async function setDepositReceived(requestId: number, received: boolean): Promise<LoanDeposit> {
    const res = await client.post<LoanDeposit>(`/lending/requests/${requestId}/deposit/received`, {received})
    return res.data
}

/**
 * Settles a deposit held at the return: all of it back, or a part kept with a reason.
 *
 * @param requestId the loan
 * @param keptCents what is kept, nothing to give all of it back
 * @param reason    why a part is kept
 * @returns the settlement
 */
export async function settleDeposit(requestId: number, keptCents: number, reason: string): Promise<Settlement> {
    const res = await client.post<Settlement>(`/lending/requests/${requestId}/deposit/settle`, {keptCents, reason})
    return res.data
}
