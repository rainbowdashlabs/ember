/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {eventGroups, events} from '@/api'
import type {AttachmentPort} from '@/components/attachments/attachment'
import type {
    EventAttachment,
    EventFieldDefault,
    FederationShareResponse,
    FieldDefaultEntry,
    PartnerPlacesView,
    ShareScope,
} from '@/api/generated/schema'

/** The starting values one appointment or one appointment template gives its attendance fields. */
export interface FieldDefaultsPort {
    get(): Promise<EventFieldDefault[]>
    set(entries: FieldDefaultEntry[]): Promise<EventFieldDefault[]>
}

/** What one partner station may do with a shared appointment or event group; templates have no such arrangement. */
export interface PartnerPlacesPort {
    list(): Promise<PartnerPlacesView[]>
    set(partnerId: number, slotBudget: number | null, partnerConfirms: boolean): Promise<void>
}

/** Whether and with which partner stations one appointment or one appointment template is shared. */
export interface FederationSharePort {
    get(): Promise<FederationShareResponse>
    set(scope: ShareScope, partnerIds?: number[], groupUids?: string[]): Promise<void>
    remove(): Promise<void>
    /** Present for an appointment and an event group, the owners partners can be handed places of. */
    places?: PartnerPlacesPort
}

/**
 * The files of one appointment as its editor writes them. A part's list leaves out the files its event
 * group hands over, which only the event group takes off.
 */
export function eventAttachmentPort(eventId: number): AttachmentPort<EventAttachment> {
    return {
        list: async () => (await events.listEventAttachments(eventId)).filter(attachment => !attachment.fromEventGroup),
        attach: (fileId, label, internal) => events.attachEventFile(eventId, fileId, label, internal),
        update: (attachmentId, label, internal) => events.updateEventAttachment(eventId, attachmentId, label, internal),
        reorder: attachmentIds => events.reorderEventAttachments(eventId, attachmentIds),
        detach: attachmentId => events.detachEventFile(eventId, attachmentId),
    }
}

/** The files an event group hands over on every part. */
export function eventGroupAttachmentPort(eventGroupId: number): AttachmentPort<EventAttachment> {
    return {
        list: () => eventGroups.listAttachments(eventGroupId),
        attach: (fileId, label, internal) => eventGroups.attachFile(eventGroupId, fileId, label, internal),
        update: (attachmentId, label, internal) => eventGroups.updateAttachment(eventGroupId, attachmentId, label, internal),
        reorder: attachmentIds => eventGroups.reorderAttachments(eventGroupId, attachmentIds),
        detach: attachmentId => eventGroups.detachFile(eventGroupId, attachmentId),
    }
}

/** The files of one appointment template, whose rows carry the template's id in a field named for an appointment. */
export function templateAttachmentPort(templateId: number): AttachmentPort<EventAttachment> {
    return {
        list: () => events.listTemplateAttachments(templateId),
        attach: (fileId, label, internal) => events.attachTemplateFile(templateId, fileId, label, internal),
        update: (attachmentId, label, internal) =>
            events.updateTemplateAttachment(templateId, attachmentId, label, internal),
        reorder: attachmentIds => events.reorderTemplateAttachments(templateId, attachmentIds),
        detach: attachmentId => events.detachTemplateFile(templateId, attachmentId),
    }
}

export function eventFieldDefaultsPort(eventId: number): FieldDefaultsPort {
    return {
        get: () => events.getFieldDefaults(eventId),
        set: entries => events.setFieldDefaults(eventId, entries),
    }
}

export function templateFieldDefaultsPort(templateId: number): FieldDefaultsPort {
    return {
        get: () => events.getTemplateFieldDefaults(templateId),
        set: entries => events.setTemplateFieldDefaults(templateId, entries),
    }
}

export function eventFederationPort(eventId: number): FederationSharePort {
    return {
        get: () => events.getFederationShare(eventId),
        set: (scope, partnerIds, groupUids) => events.setFederationShare(eventId, scope, partnerIds, groupUids),
        remove: () => events.removeFederationShare(eventId),
        places: {
            list: () => events.getPartnerPlaces(eventId),
            set: (partnerId, slotBudget, partnerConfirms) =>
                events.setPartnerPlaces(eventId, partnerId, slotBudget, partnerConfirms),
        },
    }
}

/** How an event group, and with it every part, is shared with partner stations. */
export function eventGroupFederationPort(eventGroupId: number): FederationSharePort {
    return {
        get: () => eventGroups.getFederationShare(eventGroupId),
        set: (scope, partnerIds, groupUids) => eventGroups.setFederationShare(eventGroupId, scope, partnerIds, groupUids),
        remove: () => eventGroups.removeFederationShare(eventGroupId),
        places: {
            list: () => eventGroups.getPartnerPlaces(eventGroupId),
            set: (partnerId, slotBudget, partnerConfirms) =>
                eventGroups.setPartnerPlaces(eventGroupId, partnerId, slotBudget, partnerConfirms),
        },
    }
}

export function templateFederationPort(templateId: number): FederationSharePort {
    return {
        get: () => events.getTemplateFederationShare(templateId),
        set: (scope, partnerIds, groupUids) => events.setTemplateFederationShare(templateId, scope, partnerIds, groupUids),
        remove: () => events.removeTemplateFederationShare(templateId),
    }
}
