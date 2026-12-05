/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {forms} from '@/api'
import {FormPurpose, type FormRestrictions, type FormVisibility} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'

/** The settings of a form as its editor and the creation wizard hold them, dates as typed. */
export interface FormSettingsState {
  title: string
  description: string
  shuffleQuestions: boolean
  allowEdit: boolean
  forced: boolean
  startAt: string
  endAt: string
  purpose: FormPurpose
  completionMessage: string
  completionLinkLabel: string
}

/**
 * What saving a form's settings sends, the dates as moments.
 *
 * @param completionLink the link after sending that can be offered, which a link still being typed is not
 */
export function formSettingsRequest(state: FormSettingsState, completionLink: string) {
  return {
    title: state.title,
    description: state.description,
    shuffleQuestions: state.shuffleQuestions,
    allowEdit: state.allowEdit,
    forced: state.forced,
    startAt: state.startAt ? new Date(state.startAt).toISOString() : null,
    endAt: state.endAt ? new Date(state.endAt).toISOString() : null,
    purpose: state.purpose,
    completionMessage: state.completionMessage,
    completionLink,
    completionLinkLabel: state.completionLinkLabel,
  }
}

/** Who may answer a form, as saving it sends: everyone the selection names, in either combination. */
export function restrictionsRequest(selection: RestrictionSelection): FormRestrictions {
  return {
    userTypes: selection.userTypes,
    groupIds: selection.groupIds,
    tagIds: selection.tagIds,
    memberIds: selection.memberIds,
    mode: null,
  }
}

/** Whether a form is answered by members, which is when who may answer it can be narrowed. */
export function answeredByMembers(purpose: FormPurpose): boolean {
  return purpose === FormPurpose.INTERNAL
}

/**
 * Sets how far a form reaches. An internal form has no reach at all, and the server refuses to take any
 * setting for one, so nothing is sent for it.
 */
export async function saveFormReach(formId: number, purpose: FormPurpose, visibility: FormVisibility) {
  if (answeredByMembers(purpose)) return
  await forms.setFormVisibility(formId, visibility)
}

/** The list a form of each purpose belongs to, which its editor returns to. */
export const FORM_LIST_ROUTES: Record<FormPurpose, string> = {
  [FormPurpose.INTERNAL]: 'forms-list',
  [FormPurpose.CONTACT]: 'pages-forms',
  [FormPurpose.POLL]: 'pages-polls',
}

/** The editor of a form of each purpose. */
export const FORM_EDIT_ROUTES: Record<FormPurpose, string> = {
  [FormPurpose.INTERNAL]: 'forms-edit',
  [FormPurpose.CONTACT]: 'pages-forms-edit',
  [FormPurpose.POLL]: 'pages-polls-edit',
}
