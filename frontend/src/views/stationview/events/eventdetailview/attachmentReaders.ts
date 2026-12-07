/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {eventGroups, events} from '@/api'
import type {EventAttachment} from '@/api/generated/schema'
import type {AttachmentReader, RemoteAttachmentReader} from '@/components/attachments/attachment'

/**
 * The files of an appointment, those of its event group first; all fetched through the appointment.
 *
 * @param eventId        the appointment
 * @param eventGroupMark the mark on a file its event group hands over
 */
export function eventAttachmentReader(eventId: number, eventGroupMark: string): AttachmentReader<EventAttachment> {
    return {
        list: () => events.listEventAttachments(eventId),
        fileUrl: attachmentId => events.eventAttachmentUrl(eventId, attachmentId),
        pictureUrl: (attachmentId, width) => events.eventAttachmentPictureUrl(eventId, attachmentId, width),
        sourceOf: attachment => attachment.fromEventGroup ? eventGroupMark : null,
    }
}

/** The files an event group hands over on every part, read on the event group's page. */
export function eventGroupAttachmentReader(eventGroupId: number): AttachmentReader<EventAttachment> {
    return {
        list: () => eventGroups.listAttachments(eventGroupId),
        fileUrl: attachmentId => eventGroups.attachmentUrl(eventGroupId, attachmentId),
        pictureUrl: () => '',
    }
}

/** The files a partner station's appointment hands over, listed and fetched through the federation. */
export function federatedEventAttachmentReader(stationUid: string, eventId: number): RemoteAttachmentReader {
    return {
        list: () => events.listFederatedEventAttachments(stationUid, eventId),
        fileUrl: attachmentId => events.federatedEventAttachmentUrl(stationUid, eventId, attachmentId),
    }
}
