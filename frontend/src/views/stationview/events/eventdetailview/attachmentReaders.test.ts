/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import type {EventAttachment} from '@/api/generated/schema'
import {eventAttachmentReader, eventGroupAttachmentReader, federatedEventAttachmentReader} from './attachmentReaders'

const api = vi.hoisted(() => ({
    events: {
        listEventAttachments: vi.fn(),
        eventAttachmentUrl: (eventId: number, attachmentId: number) => `/events/${eventId}/attachments/${attachmentId}/file`,
        eventAttachmentPictureUrl: (eventId: number, attachmentId: number, width: number) =>
            `/events/${eventId}/attachments/${attachmentId}/picture?w=${width}`,
        listFederatedEventAttachments: vi.fn(),
        federatedEventAttachmentUrl: (stationUid: string, eventId: number, attachmentId: number) =>
            `/federated/${stationUid}/events/${eventId}/attachments/${attachmentId}/file`,
    },
    eventGroups: {
        listAttachments: vi.fn(),
        attachmentUrl: (eventGroupId: number, attachmentId: number) => `/event-groups/${eventGroupId}/attachments/${attachmentId}/file`,
    },
}))
vi.mock('@/api', () => api)

function file(fromEventGroup: boolean): EventAttachment {
    return {
        id: 1, eventId: 12, fileId: 40, label: null, internal: false, sortOrder: 0, createdAt: '2026-05-12T10:00:00Z',
        fileName: 'laufzettel.pdf', mimeType: 'application/pdf', fileSize: 2048, contentHash: 'abc', fromEventGroup,
    }
}

/** Where each page reads its files, and which of them it marks as handed over by the event group. */
describe('attachmentReaders', () => {
    it('reads an appointment\'s files through the appointment and marks the event group\'s', async () => {
        api.events.listEventAttachments.mockResolvedValue([file(true)])
        const reader = eventAttachmentReader(12, 'Terminreihe')

        expect(await reader.list()).toHaveLength(1)
        expect(api.events.listEventAttachments).toHaveBeenCalledWith(12)
        expect(reader.fileUrl(3)).toBe('/events/12/attachments/3/file')
        expect(reader.pictureUrl(3, 192)).toBe('/events/12/attachments/3/picture?w=192')
        expect(reader.sourceOf?.(file(true))).toBe('Terminreihe')
        expect(reader.sourceOf?.(file(false))).toBeNull()
    })

    it('reads an event group\'s files without marks and without pictures', () => {
        const reader = eventGroupAttachmentReader(7)

        expect(reader.fileUrl(3)).toBe('/event-groups/7/attachments/3/file')
        expect(reader.pictureUrl(3, 192)).toBe('')
        expect(reader.sourceOf).toBeUndefined()
    })

    it('reads a partner\'s appointment files through the federation', async () => {
        api.events.listFederatedEventAttachments.mockResolvedValue([])
        const reader = federatedEventAttachmentReader('partner', 12)

        await reader.list()
        expect(api.events.listFederatedEventAttachments).toHaveBeenCalledWith('partner', 12)
        expect(reader.fileUrl(3)).toBe('/federated/partner/events/12/attachments/3/file')
    })
})
