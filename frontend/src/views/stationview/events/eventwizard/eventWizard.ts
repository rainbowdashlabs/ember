/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {RegistrationFieldDefinition} from '@/api/generated/schema'
import type {WizardStep} from '@/components/wizard/useWizard'
import {
  createEventFormState,
  endsBeforeStart,
  eventFormComplete,
  type EventFormState,
} from '../eventeditview/eventFormState'

/**
 * Every answer of the appointment wizard: the appointment form as the editor holds it, the template it
 * started from and the questions that template brought. The form itself lives in the editor's state, which
 * the steps write to; these answers mirror it, so the wizard's draft keeps what was entered.
 */
export interface EventWizardAnswers {
  /** Whether the reader has chosen how to start: from a template or without one. */
  started: boolean
  /** The appointment template the form was filled from, or null for none. */
  eventTemplateId: number | null
  form: EventFormState
  questions: RegistrationFieldDefinition[]
}

/** The answers of a wizard nobody has started: an empty appointment form. */
export function initialEventAnswers(): EventWizardAnswers {
  return {started: false, eventTemplateId: null, form: createEventFormState(), questions: []}
}

/** Which step a wizard step is, so the view and the summary can refer to them. */
export const EventWizardSteps = {
  TEMPLATE: 'template',
  WHAT: 'what',
  WHERE: 'where',
  WHO: 'who',
  REGISTRATION: 'registration',
  FEE: 'fee',
  ATTENDANCE: 'attendance',
  PARTNERS: 'partners',
  SUMMARY: 'summary',
} as const

/** What the appointment wizard asks besides the form, decided by the station and the reader. */
export interface EventWizardOffers {
  /** Whether the station has appointment templates to start from. */
  templates: boolean
  /** Whether the reader may share appointments and the station has partners to share with. */
  partners: boolean
  /** Whether the station keeps its finances, the reader keeps the books of an account, and the appointment is one-off. */
  fee: boolean
}

/**
 * The steps of the appointment wizard, in order. Starting from a template is asked only where there are
 * templates, sharing only where there are partners and the reader may share, a fee only where the reader may ask one
 * on a one-off appointment. The attendance sheet is chosen before
 * the places, so the sheet's place fields can be taken over there, tied to the sheet. What and when needs what the
 * editor cannot save without, and an end that is not before the start; everything after it may be left as
 * it is.
 *
 * @param text   the translated texts of a step, by its id and the text's name, read whenever they are shown
 * @param offers what the station and the reader make available
 */
export function eventWizardSteps(
    text: (stepId: string, part: 'label' | 'title' | 'explanation') => string,
    offers: EventWizardOffers,
): WizardStep<EventWizardAnswers>[] {
  const step = (id: string, rest: Partial<WizardStep<EventWizardAnswers>> = {}): WizardStep<EventWizardAnswers> => ({
    id,
    label: () => text(id, 'label'),
    title: () => text(id, 'title'),
    explanation: () => text(id, 'explanation'),
    ...rest,
  })
  const s = EventWizardSteps
  return [
    step(s.TEMPLATE, {applies: () => offers.templates, valid: a => a.started}),
    step(s.WHAT, {valid: a => eventFormComplete(a.form) && !endsBeforeStart(a.form.startTime, a.form.endTime)}),
    step(s.ATTENDANCE, {optional: true}),
    step(s.WHERE, {optional: true}),
    step(s.WHO, {optional: true}),
    step(s.REGISTRATION, {optional: true}),
    step(s.FEE, {applies: () => offers.fee, optional: true}),
    step(s.PARTNERS, {applies: () => offers.partners, optional: true}),
    step(s.SUMMARY),
  ]
}
