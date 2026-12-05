/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {EventGroupPartCreateRequest} from '@/api/generated/schema'
import {localInputToInstant} from '@/util/format'
import {endsBeforeStart} from '../eventeditview/eventFormState'

/** An appointment of an event group as it is written before it is created: name, start and end as typed. */
export interface NewPart {
  name: string
  start: string
  end: string
}

/**
 * Whether the appointment can be created: it has a name, a start and an end that is not before the start,
 * by the rule every appointment follows.
 */
export function newPartComplete(part: NewPart): boolean {
  return part.name.trim() !== '' && part.start !== '' && part.end !== '' && !endsBeforeStart(part.start, part.end)
}

/**
 * What creating the appointment straight into a set of the event group sends. The parts editor and the
 * creation wizard both create appointments of an event group through this.
 */
export function partCreateRequest(part: NewPart, setId: number): EventGroupPartCreateRequest {
  return {
    setId,
    name: part.name,
    description: null,
    startTime: localInputToInstant(part.start),
    endTime: localInputToInstant(part.end),
  }
}
