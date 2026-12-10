/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {RemoteAttachment} from '@/api/generated/schema'

/**
 * A file of the media library hung on an entry, such as an appointment or an inventory, with the label,
 * the order and the visibility the entry gives it. Every owner's attachment has this shape; an owner's
 * own fields beside it are ignored here.
 */
export interface Attachment {
    id: number
    fileId: number
    fileName: string
    mimeType: string
    fileSize: number
    contentHash: string
    label: string | null
    internal: boolean
    /** Whether lending partners see it, for owners whose files can be shown in lending; left out elsewhere. */
    sharedInLending?: boolean
    /** Whether members and the public see it, for owners whose files can be shown in lending; left out elsewhere. */
    sharedPublicly?: boolean
    sortOrder: number
    createdAt: string
}

/**
 * The files of one entry, as the editing card reads and writes them.
 *
 * <p>The owner is fixed when the port is made, so nothing that uses it ever reads an owner off a row.
 */
export interface AttachmentPort<T extends Attachment = Attachment> {
    list(): Promise<T[]>
    attach(fileId: number, label: string | null, internal: boolean): Promise<T>
    update(
        attachmentId: number,
        label: string | null,
        internal: boolean,
        sharedInLending?: boolean,
        sharedPublicly?: boolean,
    ): Promise<void>
    reorder(attachmentIds: number[]): Promise<void>
    detach(attachmentId: number): Promise<void>
}

/** Where the files a page hands over are read and fetched from. */
export interface AttachmentReader<T extends Attachment = Attachment> {
    list(): Promise<T[]>
    fileUrl(attachmentId: number): string
    /** Where the picture of a file is fetched from, or empty where the owner offers none. */
    pictureUrl(attachmentId: number, width: number): string
    /**
     * Where a file comes from, where the list mixes another source's files with the entry's own: the mark
     * shown on it, or null for one of the entry's own. Left out where the list holds only the entry's own.
     */
    sourceOf?(attachment: T): string | null
}

/** Where the files a partner station's entry hands over are listed and fetched from. */
export interface RemoteAttachmentReader<T extends RemoteAttachment = RemoteAttachment> {
    list(): Promise<T[]>
    fileUrl(attachmentId: number): string
    /** Where a file comes from, where the list mixes several sources: the mark shown on it, or null for none. */
    sourceOf?(attachment: T): string | null
}
