/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {EventType, QueueOrder, type EventFieldEntry, type RegistrationDeadline} from '@/api/generated/schema'
import {emptyRestriction} from '@/components/input/restriction'
import {noDeadline} from '../eventshared/registrationDeadline'

/**
 * The values a freshly opened event editor starts with. Every key is named
 * exactly like the prop the editor body binds for it.
 */
export function createEventFormState() {
  return {
    name: '',
    description: '',
    categoryId: '',
    templateId: '',
    eventType: EventType.ONE_TIME as string,
    dayOfWeek: '1',
    startTime: '',
    endTime: '',
    repeatUntil: '',
    repeatCount: undefined as number | undefined,
    requiresRegistration: false,
    requiresConfirmation: false,
    registrationDeadline: noDeadline() as RegistrationDeadline,
    withdrawalDeadline: noDeadline() as RegistrationDeadline,
    registrationLimit: undefined as number | undefined,
    queueOrder: QueueOrder.TIME as QueueOrder,
    minRegistrations: undefined as number | undefined,
    thresholdDays: undefined as number | undefined,
    restriction: emptyRestriction(),
    viewRestriction: emptyRestriction(),
    fields: [] as EventFieldEntry[],
    reminders: [] as number[],
  }
}

/**
 * The kind of appointment a form names, read back from the known kinds, or nothing where the form
 * holds a value that is none of them.
 */
export function eventTypeNamed(value: string | null | undefined): EventType | undefined {
  return Object.values(EventType).find(type => type === value)
}

/**
 * Shape of the event editor form state.
 */
export type EventFormState = ReturnType<typeof createEventFormState>

/**
 * Whether an appointment ends before it begins. An appointment may run past midnight and over several days,
 * so only the one order that cannot happen is refused. The form, its schedule fields and the creation wizard
 * all check this one rule.
 */
export function endsBeforeStart(startTime: string, endTime: string): boolean {
    return !!startTime && !!endTime && new Date(endTime) < new Date(startTime)
}

/** Whether an appointment has what it cannot be saved without: a name, a start and an end. */
export function eventFormComplete(state: Pick<EventFormState, 'name' | 'startTime' | 'endTime'>): boolean {
    return !!state.name && !!state.startTime && !!state.endTime
}
