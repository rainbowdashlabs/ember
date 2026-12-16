/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {
  EventFieldEntry,
  EventGroupDetails,
  EventGroupSettingsRequest,
  RegistrationFieldDefinition,
} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {emptyRestriction} from '@/components/input/restriction'
import type {WizardStep} from '@/components/wizard/useWizard'
import {emptyEventGroupDetails} from '../eventgroupeditview/useEventGroupEditor'
import type {SetRow} from '../eventgroupeditview/eventGroupSetRow'
import {newPartComplete, type NewPart} from '../eventgroupeditview/newPart'

/** An appointment of the new event group: what it is, the block it goes into by its place in the list, and whether it is required. */
export interface DraftPart extends NewPart {
  /** Stays with the appointment while others are added, removed or moved, so its row stays its own. */
  key: string
  /** The block it goes into, by its place in the list of blocks, since the blocks have no ids before they exist. */
  setIndex: number
  required: boolean
}

/**
 * Every answer of the event group wizard. The event group itself lives in the editor state the steps write to;
 * these answers mirror it, so the draft keeps what was entered. The appointments live only here until the
 * group is created.
 */
export interface EventGroupWizardAnswers {
  /** The appointment template the group was filled from, or null for none. */
  templateId: number | null
  details: EventGroupDetails
  sets: SetRow[]
  registration: RestrictionSelection
  view: RestrictionSelection
  questions: RegistrationFieldDefinition[]
  fields: EventFieldEntry[]
  /** The date settings: category, attendance template with its pre-fills, and reminders. */
  settings: EventGroupSettingsRequest
  /** Whether and with whom the group is shared, as the share card holds it. */
  share: Record<string, unknown>
  parts: DraftPart[]
}

/** The answers of a wizard nobody has started: an empty event group with one block of all its appointments. */
export function initialEventGroupAnswers(defaultSetName: string): EventGroupWizardAnswers {
  return {
    templateId: null,
    details: emptyEventGroupDetails(),
    sets: [{id: null, name: defaultSetName, minimum: 1, maximum: null}],
    registration: emptyRestriction(),
    view: emptyRestriction(),
    questions: [],
    fields: [],
    settings: {templateId: null, categoryId: null, reminderDays: [], fieldDefaults: []},
    share: {},
    parts: [],
  }
}

/** An appointment nobody has written yet, in the first block. */
export function blankPart(): DraftPart {
  return {key: `${Date.now()}-${Math.random().toString(36).slice(2)}`, name: '', start: '', end: '', setIndex: 0, required: false}
}

/**
 * The blocks the appointments point at after the blocks changed. A block keeps its appointments where it was
 * moved or renamed in place; the appointments of a block that is gone go into the first block. Blocks replaced
 * as a whole, as when a draft is resumed or the group is read back, are no change: the positions stay.
 *
 * @param before the blocks as they were
 * @param after  the blocks as they are now, the same objects for a block that was only moved
 */
export function remapSetIndexes<S extends object>(parts: DraftPart[], before: readonly S[], after: readonly S[]): DraftPart[] {
  if (!before.some(block => after.includes(block))) return parts
  const indexOf = (old: number): number => {
    const block = before[old]
    if (block === undefined) return 0
    const found = after.indexOf(block)
    if (found >= 0) return found
    return before.length === after.length ? old : 0
  }
  return parts.map(part => {
    const setIndex = indexOf(part.setIndex)
    return setIndex === part.setIndex ? part : {...part, setIndex}
  })
}

/** Which step a wizard step is, so the view and the summary can refer to them. */
export const EventGroupWizardSteps = {
  TEMPLATE: 'template',
  ABOUT: 'about',
  BLOCKS: 'blocks',
  APPOINTMENTS: 'appointments',
  SIGN_UP: 'signUp',
  FEE: 'fee',
  WHO: 'who',
  QUESTIONS: 'questions',
  PARTNERS: 'partners',
  SUMMARY: 'summary',
} as const

/** What the event group wizard asks besides the group, decided by the station and the reader. */
export interface EventGroupWizardOffers {
  templates: boolean
  partners: boolean
  /** Whether the station keeps its finances and the reader keeps the books of an account. */
  fee: boolean
}

/**
 * The steps of the event group wizard, in order. The blocks come before the appointments, so each appointment
 * can be put into its block as it is written. A group needs a name and at least one appointment, each with a
 * name, start and end, in a block that exists; the rest may be left as it is. A fee is asked only where the reader
 * may ask one.
 *
 * @param text   the translated texts of a step, by its id and the text's name, read whenever they are shown
 * @param offers what the station and the reader make available
 */
export function eventGroupWizardSteps(
    text: (stepId: string, part: 'label' | 'title' | 'explanation') => string,
    offers: EventGroupWizardOffers,
): WizardStep<EventGroupWizardAnswers>[] {
  const step = (id: string, rest: Partial<WizardStep<EventGroupWizardAnswers>> = {}): WizardStep<EventGroupWizardAnswers> => ({
    id,
    label: () => text(id, 'label'),
    title: () => text(id, 'title'),
    explanation: () => text(id, 'explanation'),
    ...rest,
  })
  const s = EventGroupWizardSteps
  return [
    step(s.TEMPLATE, {applies: () => offers.templates, optional: true}),
    step(s.ABOUT, {valid: a => (a.details.name ?? '').trim() !== ''}),
    step(s.BLOCKS, {valid: a => a.sets.length > 0 && a.sets.every(set => set.name.trim() !== '')}),
    step(s.APPOINTMENTS, {
      valid: a => a.parts.length > 0 && a.parts.every(part => newPartComplete(part) && part.setIndex < a.sets.length),
    }),
    step(s.SIGN_UP, {optional: true}),
    step(s.FEE, {applies: () => offers.fee, optional: true}),
    step(s.WHO, {optional: true}),
    step(s.QUESTIONS, {optional: true}),
    step(s.PARTNERS, {applies: () => offers.partners, optional: true}),
    step(s.SUMMARY),
  ]
}
