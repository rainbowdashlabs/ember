/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, type Ref} from 'vue'
import {eventGroups, events, memberGroups as memberGroupsApi, stationMembers, userTags as userTagsApi} from '@/api'
import type {RequirementOwner} from '@/api/appointmentDocuments'
import type {
  EventFieldEntry,
  EventGroupDetail,
  EventGroupDetails,
  MemberGroup,
  MemberWithName,
  RegistrationDeadline,
  RegistrationFieldDefinition,
  UserTag,
} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {emptyRestriction, toRestriction} from '@/components/input/restriction'
import {useEventFederationShare} from '../eventeditview/useEventFederationShare'
import {eventGroupFederationPort, templateFieldDefaultsPort} from '../eventeditview/eventOwnerPorts'
import {deadlineRuleOf, noDeadline} from '../eventshared/registrationDeadline'
import {useDocumentRequirements} from '../eventshared/useDocumentRequirements'
import {entryOf, namedEntries} from '../eventshared/eventQuestions'
import {useEventGroupSettings} from './useEventGroupSettings'
import {groupFieldsOf, groupQuestionsOf, newByName, useEventGroupTemplate} from './eventGroupTemplate'
import type {SetRow} from './eventGroupSetRow'

/** The details of an event group nobody has filled in yet. */
export function emptyEventGroupDetails(): EventGroupDetails {
  return {
    name: '', description: null, registrationLimit: null, registrationDeadline: noDeadline(), requiresConfirmation: false,
    color: null, minRegistrations: null, thresholdDays: null, partRegistrationLimit: null, queueOrder: null,
  }
}

/** Where the documents to bring of an event group are kept. */
export function eventGroupRequirementOwner(id: number): RequirementOwner {
  return {kind: 'events/groups', id}
}

/**
 * Everything an event group is written with and the writing of it: its details, sets, audiences, questions and
 * fields, its date settings, documents to bring and partner share, and the choices the form offers. The event
 * group editor and the creation wizard both build on this, so a template fills both the same way and a new event
 * group is created the same way from both.
 *
 * @param canFederate whether the reader may share event groups with partner stations
 * @param defaultSetName the name the one set of a new event group starts with
 */
export function useEventGroupEditor(canFederate: Ref<boolean>, defaultSetName: string) {
  const federationShare = useEventFederationShare(canFederate)
  const detail = ref<EventGroupDetail | null>(null)
  const groups = ref<MemberGroup[]>([])
  const tags = ref<UserTag[]>([])
  const members = ref<MemberWithName[]>([])
  const groupMembers = ref(new Map<number, MemberWithName[]>())
  const details = ref<EventGroupDetails>(emptyEventGroupDetails())
  const sets = ref<SetRow[]>([{id: null, name: defaultSetName, minimum: 1, maximum: null}])
  const registration = ref<RestrictionSelection>(emptyRestriction())
  const view = ref<RestrictionSelection>(emptyRestriction())
  const questions = ref<RegistrationFieldDefinition[]>([])
  const fields = ref<EventFieldEntry[]>([])
  const withdrawalDeadline = ref<RegistrationDeadline>(noDeadline())
  const dateSettings = useEventGroupSettings(() => fields.value
      .map(field => field.attendanceFieldId)
      .filter((id): id is number => id != null))
  const requirements = useDocumentRequirements()
  const fromTemplate = useEventGroupTemplate()

  /** Reads the groups, tags and members the form offers. */
  async function loadChoices() {
    const [memberGroups, userTags, stationMemberList] = await Promise.all([
      memberGroupsApi.listGroups(),
      userTagsApi.listChoosableTags(),
      stationMembers.listMembers().catch(() => [] as MemberWithName[]),
    ])
    groups.value = memberGroups
    tags.value = userTags
    members.value = stationMemberList
    const ofGroups = await Promise.all(memberGroups.map(async group =>
        [group.id, await memberGroupsApi.getGroupMembers(group.id).catch(() => [] as MemberWithName[])] as const))
    groupMembers.value = new Map(ofGroups)
  }

  /** Reads the withdrawal deadline of a stored event group, which is kept beside it. */
  async function loadWithdrawalDeadline(eventGroupId: number) {
    withdrawalDeadline.value = deadlineRuleOf((await events.getWithdrawalDeadline({kind: 'group', id: eventGroupId})).rule)
  }

  /** Fills the form from the stored event group. */
  function fill(loadedDetail: EventGroupDetail) {
    detail.value = loadedDetail
    details.value = {...loadedDetail.eventGroup.details}
    sets.value = loadedDetail.sets.map(set => ({id: set.id, name: set.name, minimum: set.minimum, maximum: set.maximum}))
    registration.value = toRestriction(loadedDetail.registration)
    view.value = toRestriction(loadedDetail.view)
    questions.value = loadedDetail.questions.map(({name, fieldType, config, overview}) => ({name, fieldType, config, overview}))
    fields.value = loadedDetail.fields.map(field => ({...entryOf(field), id: field.id}))
  }

  /**
   * Fills a new event group from an appointment template: its description, category, attendance template with
   * its pre-fills, reminders, the fields an event group can take, its questions, documents to bring, withdrawal
   * deadline and audiences. Times and sets stay as they are; the files are attached once it is saved.
   */
  async function applyTemplate(templateId: number) {
    const template = await fromTemplate.read(templateId)
    if (template.template.description) details.value = {...details.value, description: template.template.description}
    dateSettings.takeFrom(template)
    await dateSettings.fieldDefaults.takeFrom(templateFieldDefaultsPort(templateId))
    const taken = groupFieldsOf(template.fields, template.template.attendanceTemplateId != null)
    const newFields = newByName(fields.value, taken.kept)
    const newQuestions = newByName(questions.value, groupQuestionsOf(template))
    fields.value = [...fields.value, ...newFields.added]
    questions.value = [...questions.value, ...newQuestions.added]
    fromTemplate.leftOut.value = taken.leftOut
    fromTemplate.present.value = [...newFields.present, ...newQuestions.present]
    if (template.restriction) {
      registration.value = toRestriction(template.restriction.register)
      view.value = toRestriction(template.restriction.view)
    }
    await requirements.takeFrom({kind: 'event-templates', id: templateId})
    withdrawalDeadline.value = deadlineRuleOf((await events.getWithdrawalDeadline({kind: 'template', id: templateId})).rule)
  }

  /** The details as they are saved: an empty description and a minimum of none or zero, with its days, left out. */
  function detailsToSave(): EventGroupDetails {
    const entered = details.value
    return {
      name: entered.name ?? '',
      description: entered.description?.trim() ? entered.description : null,
      registrationLimit: entered.registrationLimit ?? null,
      registrationDeadline: deadlineRuleOf(entered.registrationDeadline),
      requiresConfirmation: entered.requiresConfirmation ?? false,
      color: entered.color || null,
      minRegistrations: entered.minRegistrations || null,
      thresholdDays: entered.minRegistrations ? entered.thresholdDays ?? null : null,
      partRegistrationLimit: entered.partRegistrationLimit || null,
      queueOrder: entered.queueOrder ?? null,
    }
  }

  /** The sets as they are saved. */
  function setDrafts(): SetRow[] {
    return sets.value.map(set => ({id: set.id, name: set.name, minimum: set.minimum, maximum: set.maximum}))
  }

  /**
   * Creates the event group with everything that goes in the same request, and fills the form from it.
   *
   * @param appointmentId an appointment taken in as the first part in the same request, or null
   */
  async function createEventGroup(appointmentId: number | null): Promise<EventGroupDetail> {
    const created = await eventGroups.createEventGroup({
      details: detailsToSave(),
      sets: setDrafts(),
      registration: registration.value,
      view: view.value,
      questions: namedEntries(questions.value),
      fields: namedEntries(fields.value),
      appointmentId,
      categoryId: dateSettings.categoryId.value ? Number(dateSettings.categoryId.value) : null,
    })
    fill(created)
    return created
  }

  /** Saves a stored event group with what the form holds, and fills the form from it. */
  async function updateEventGroup(id: number) {
    fill(await eventGroups.updateEventGroup(id, detailsToSave(), setDrafts(), {
      registration: registration.value,
      view: view.value,
    }, namedEntries(questions.value), namedEntries(fields.value)))
  }

  /**
   * Writes what is saved after the event group itself: its date settings, withdrawal deadline, documents to bring
   * and partner share.
   * A new event group that is not shared sends nothing about sharing, since there is nothing to take away.
   *
   * @param existed whether the event group existed before this save
   */
  async function writeSettings(savedId: number, existed: boolean) {
    await dateSettings.save(savedId)
    await events.setWithdrawalDeadline({kind: 'group', id: savedId}, withdrawalDeadline.value)
    await requirements.save(eventGroupRequirementOwner(savedId))
    if (existed || federationShare.state.federationShared) {
      await federationShare.save(eventGroupFederationPort(savedId))
    }
  }

  return {
    federationShare,
    detail,
    groups,
    tags,
    members,
    groupMembers,
    details,
    sets,
    registration,
    view,
    questions,
    fields,
    withdrawalDeadline,
    loadWithdrawalDeadline,
    dateSettings,
    requirements,
    fromTemplate,
    loadChoices,
    fill,
    applyTemplate,
    detailsToSave,
    createEventGroup,
    updateEventGroup,
    writeSettings,
  }
}

/** The editor state {@link useEventGroupEditor} returns. */
export type EventGroupEditor = ReturnType<typeof useEventGroupEditor>
