/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {FormPurpose, FormVisibility} from '@/api/generated/schema'
import type {ChoiceCard} from '@/components/input/ChoiceCards.vue'
import type {RestrictionSelection} from '@/api/types'
import {emptyRestriction} from '@/components/input/restriction'
import type {WizardStep} from '@/components/wizard/useWizard'
import {isOfferableLink} from '@/util/completionLink'
import {QUESTION_TYPES_BY_PURPOSE} from '@/api/forms'
import type {FormSettingsState} from '../builderview/formRequests'
import type {PageDraft} from '../builderview/types'

/** Every answer of the form wizard: the form's settings as the builder holds them, its reach, who answers and its questions. */
export interface FormWizardAnswers {
  /** What the form is for, which decides the question types; null until the reader chose. */
  purpose: FormPurpose | null
  settings: Omit<FormSettingsState, 'purpose'>
  completionLink: string
  visibility: FormVisibility
  restriction: RestrictionSelection
  pages: PageDraft[]
}

/** The settings of a form nobody has filled in: answers can be changed, the order is kept. */
export function initialFormSettings(): Omit<FormSettingsState, 'purpose'> {
  return {
    title: '', description: '', shuffleQuestions: false, allowEdit: true, forced: false, startAt: '', endAt: '',
    completionMessage: '', completionLinkLabel: '',
  }
}

/**
 * The answers of a wizard nobody has started.
 *
 * @param purpose a purpose the page that opened the wizard already settled, or null to ask it
 * @param pages   the empty layout the builder starts from
 */
export function initialFormAnswers(purpose: FormPurpose | null, pages: PageDraft[]): FormWizardAnswers {
  return {
    purpose,
    settings: initialFormSettings(),
    completionLink: '',
    visibility: FormVisibility.PUBLIC,
    restriction: emptyRestriction(),
    pages,
  }
}

/** The purposes a form can have, as cards with what each one means. The wizard and its help article show these. */
export function formPurposeOptions(t: (key: string) => string): ChoiceCard<FormPurpose>[] {
  return Object.values(FormPurpose).map(value => ({
    value,
    label: t(`formWizard.purposes.${value}`),
    hint: t(`formWizard.purposes.${value}Hint`),
    testId: `form-wizard-purpose-${value}`,
  }))
}

/** Which step a wizard step is, so the view and the summary can refer to them. */
export const FormWizardSteps = {
  PURPOSE: 'purpose',
  BASICS: 'basics',
  QUESTIONS: 'questions',
  AFTER: 'after',
  SUMMARY: 'summary',
} as const

/**
 * The questions that do not fit the purpose, which the server refuses on a form of that kind: a rating,
 * for example, after the purpose changed to a public form.
 */
export function unfittingQuestions(pages: readonly PageDraft[], purpose: FormPurpose | null): PageDraft['questions'] {
  if (purpose === null) return []
  const offered = QUESTION_TYPES_BY_PURPOSE[purpose]
  return pages.flatMap(page => page.questions).filter(question => !offered.includes(question.questionType))
}

/** How many questions the layout holds over all its pages. */
export function questionCount(pages: readonly PageDraft[]): number {
  return pages.reduce((count, page) => count + page.questions.length, 0)
}

/**
 * The steps of the form wizard, in order. A form needs a purpose, a title and at least one question, each of
 * a type its purpose offers; a link after sending has to be one the form can offer, as in the builder.
 *
 * @param text the translated texts of a step, by its id and the text's name, read whenever they are shown
 */
export function formWizardSteps(text: (stepId: string, part: 'label' | 'title' | 'explanation') => string):
    WizardStep<FormWizardAnswers>[] {
  const step = (id: string, rest: Partial<WizardStep<FormWizardAnswers>> = {}): WizardStep<FormWizardAnswers> => ({
    id,
    label: () => text(id, 'label'),
    title: () => text(id, 'title'),
    explanation: () => text(id, 'explanation'),
    ...rest,
  })
  const s = FormWizardSteps
  return [
    step(s.PURPOSE, {valid: a => a.purpose !== null}),
    step(s.BASICS, {valid: a => a.settings.title.trim() !== ''}),
    step(s.QUESTIONS, {valid: a => questionCount(a.pages) > 0 && unfittingQuestions(a.pages, a.purpose).length === 0}),
    step(s.AFTER, {optional: true, valid: a => isOfferableLink(a.completionLink)}),
    step(s.SUMMARY),
  ]
}
