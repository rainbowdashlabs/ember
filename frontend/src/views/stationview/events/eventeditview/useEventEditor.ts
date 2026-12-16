/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, watch, type Ref} from 'vue'
import {events} from '@/api'
import type {EventAttachment, RegistrationDeadline, RegistrationFieldDefinition} from '@/api/generated/schema'
import {useEventForm} from './useEventForm'
import {createEventFormState} from './eventFormState'
import {useEventGroupPart} from './useEventGroupPart'
import {useEventEditData} from './useEventEditData'
import {useEventFieldDefaults} from './useEventFieldDefaults'
import {useEventFederationShare} from './useEventFederationShare'
import {useAttachments} from '@/components/attachments/useAttachments'
import {
  eventAttachmentPort, eventFederationPort, eventFieldDefaultsPort, templateFederationPort, templateFieldDefaultsPort,
} from './eventOwnerPorts'
import {useDocumentRequirements} from '../eventshared/useDocumentRequirements'
import {namedEntries} from '../eventshared/eventQuestions'
import {deadlineRuleOf, noDeadline} from '../eventshared/registrationDeadline'

/** A question as an appointment editor works on it: its definition, without the id of wherever it is stored. */
export function asDefinition(field: RegistrationFieldDefinition): RegistrationFieldDefinition {
  return {
    name: field.name,
    fieldType: field.fieldType,
    config: field.config,
    overview: field.overview,
  }
}

/** What applying an appointment template could not take over as it was, for the share card to show. */
export interface CarriedNotes {
  /** Whether the template's share was left out, since the reader may not share appointments. */
  shareSkipped: boolean
  /** How many of the template's partner stations were dropped, as no partners any more. */
  droppedPartners: number
}

/**
 * Everything an appointment is written with besides its form, and the writing of it: the attendance data
 * the form offers, the questions, documents to sign, field starting values, the partner share and the
 * files. The appointment editor and the creation wizard both build on this, so a template carries the same
 * into both and an appointment is written the same way from both.
 *
 * @param eventId     the appointment being edited, or null for a new one
 * @param canFederate whether the reader may share appointments with partner stations
 * @param t           the translation function, for what the attachment uploads report
 */
export function useEventEditor(
    eventId: () => number | null,
    canFederate: Ref<boolean>,
    t: (key: string, values?: Record<string, unknown>) => string,
) {
  const form = useEventForm()
  const groupPart = useEventGroupPart(eventId, form.state)
  const attachments = useAttachments(() => {
    const id = eventId()
    return id === null ? null : eventAttachmentPort(id)
  }, t)
  const data = useEventEditData(
      () => form.state.templateId,
      () => form.state.fields.map(f => f.attendanceFieldId).filter((id): id is number => id != null),
  )
  const fieldDefaults = useEventFieldDefaults()
  const federationShare = useEventFederationShare(canFederate)
  const documentRequirements = useDocumentRequirements()
  const registrationFields = ref<RegistrationFieldDefinition[]>([])

  /**
   * The files of the applied template, which the server hangs on the appointment when it creates it.
   * The appointment does not exist before that, so they are only named here.
   */
  const templateFiles = ref<EventAttachment[]>([])

  /** The ids of the fields on the attendance sheet the form holds now. */
  function sheetFieldIds(): number[] {
    return data.props.value.attendanceFields.map(field => field.id)
  }

  watch(sheetFieldIds, ids => fieldDefaults.keepOnly(ids))

  /**
   * Loads the questions the appointment already asks, dropping their ids: the editor works on definitions
   * and the whole set is replaced on save.
   */
  async function loadRegistrationFields(id: number) {
    const loadedFields = await events.listRegistrationFields(id)
    registrationFields.value = loadedFields.map(asDefinition)
  }

  /**
   * Takes the template's field starting values, its partner share and its files over. Starting values for
   * fields that are not on the form's attendance sheet are dropped. A share is skipped for somebody who may
   * not share appointments, so the save does not fail on a share they could not have set by hand either.
   * The files are named for a new appointment, which the server attaches them to on creation, and attached
   * straight away to an appointment that already exists.
   */
  async function takeOverCarried(templateId: number): Promise<CarriedNotes> {
    await fieldDefaults.takeFrom(templateFieldDefaultsPort(templateId))
    fieldDefaults.keepOnly(sheetFieldIds())
    const share = await federationShare.takeFrom(templateFederationPort(templateId))
    const files = await events.listTemplateAttachments(templateId)
    if (eventId() !== null) {
      await attachments.attachMissing(files)
    } else {
      templateFiles.value = files
    }
    return {shareSkipped: share.skipped, droppedPartners: share.droppedPartners}
  }

  /**
   * Fills the form from an appointment template, its registration questions and documents included.
   *
   * <p>The questions join the list rather than arriving only on the server: the list is what is written
   * back on save, so a question it did not hold would be removed again by the same save that created the
   * appointment.
   */
  async function applyEventTemplate(templateId: number): Promise<CarriedNotes> {
    const [detail, withdrawal] = await Promise.all([
      events.getTemplate(templateId),
      events.getWithdrawalDeadline({kind: 'template', id: templateId}),
    ])
    form.applyTemplate(detail)
    form.state.withdrawalDeadline = deadlineRuleOf(withdrawal.rule)
    registrationFields.value = [...registrationFields.value, ...detail.registrationFields.map(asDefinition)]
    await documentRequirements.takeFrom({kind: 'event-templates', id: templateId})
    return takeOverCarried(templateId)
  }

  /**
   * Empties everything back to a new appointment nobody has filled in: the form, the template it came
   * from, the questions, documents, field starting values, the share and the template's files. The creation
   * wizard does this when the reader chooses a different start, so two templates do not pile up.
   */
  function reset() {
    Object.assign(form.state, createEventFormState())
    form.appliedTemplateId.value = null
    registrationFields.value = []
    templateFiles.value = []
    documentRequirements.chosen.value = []
    fieldDefaults.defaults.value = new Map()
    federationShare.clear()
  }

  /** The withdrawal deadline to store: none where nobody signs up, since there is nothing to withdraw from. */
  function withdrawalToSave(): RegistrationDeadline {
    return form.state.requiresRegistration ? form.state.withdrawalDeadline : noDeadline()
  }

  /**
   * Writes everything that hangs off an appointment once the appointment itself is saved: field starting
   * values, reminders, the withdrawal deadline of an appointment of its own, the waiting list order or a
   * part's own limit, fields, questions, the partner share, the documents to sign and, for a new
   * appointment, the files added before it existed.
   *
   * @param savedEventId the appointment to write into
   * @param existed      whether the appointment existed before this save, so its field defaults are replaced
   *                     rather than created and no pending files are attached
   */
  async function writeParts(savedEventId: number, existed: boolean) {
    const inGroup = groupPart.part.value !== null
    await fieldDefaults.save(eventFieldDefaultsPort(savedEventId), existed)
    await events.setEventReminders(savedEventId, form.state.reminders)
    if (!inGroup) await events.setWithdrawalDeadline({kind: 'event', id: savedEventId}, withdrawalToSave())
    const queueOrder = form.queueOrderToSave()
    if (queueOrder && !inGroup) await events.setQueueOrder(savedEventId, queueOrder)
    if (inGroup) await groupPart.saveOwnLimit(savedEventId, form.state.registrationLimit || null)
    await events.setEventFields(savedEventId, {fields: form.namedFields()})
    if (!inGroup) {
      await events.setRegistrationFields(savedEventId, namedEntries(registrationFields.value))
      await federationShare.save(eventFederationPort(savedEventId))
    }
    await documentRequirements.save({kind: 'events', id: savedEventId})
    if (eventId() === null) {
      await attachments.attachPendingTo(eventAttachmentPort(savedEventId), new Set(templateFiles.value.map(file => file.fileId)))
    }
  }

  return {
    form,
    groupPart,
    attachments,
    data,
    fieldDefaults,
    federationShare,
    documentRequirements,
    registrationFields,
    templateFiles,
    sheetFieldIds,
    loadRegistrationFields,
    takeOverCarried,
    applyEventTemplate,
    reset,
    writeParts,
  }
}

/** The editor state {@link useEventEditor} returns. */
export type EventEditor = ReturnType<typeof useEventEditor>

/**
 * What the share card shows about a template's share that could not be taken over as it was: skipped for
 * somebody who may not share, or partners dropped that are no partners any more. Empty where all came over.
 */
export function federationNoteOf(notes: CarriedNotes, t: (key: string, values?: Record<string, unknown>) => string): string {
  if (notes.shareSkipped) return t('events.federationTemplateSkipped')
  if (notes.droppedPartners > 0) return t('events.federationTemplatePartnersDropped', {count: notes.droppedPartners})
  return ''
}
