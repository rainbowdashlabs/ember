/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {FieldType, StationModule, type FieldSet, type ProfileFieldAssignment} from '@/api/generated/schema'
import {STATION_MODULE_OPTIONS} from '@/data/stationModules'
import type {EditableField, FieldSettings} from '@/api/profileFields'
import type {Audience} from '@/composables/useFieldsConfig'

/** Looks up a help text. */
type Translate = (key: string) => string

/** A question of the station's profile with the settings the table shows. */
function question(id: number, name: string, fieldType: FieldType, required: boolean, readonly: boolean,
                  config: FieldSettings = {}): EditableField {
  return {id, name, fieldType, required, readonly, keepOnArchive: true, width: null, config, shownIfFieldId: null, fieldSetId: null, setPosition: 0}
}

/** Three questions of a station's profile: a phone number, a birth date and a clothing size. */
export const DEMO_FIELDS: EditableField[] = [
  {...question(1, 'Telefonnummer', FieldType.TEXT, true, false), fieldSetId: 1},
  question(2, 'Geburtsdatum', FieldType.BIRTH_DATE, true, true),
  question(3, 'Kleidergröße', FieldType.CHOICE, false, false, {options: ['S', 'M', 'L', 'XL']}),
]

/** One group of fields, holding the phone number, whose name stands above it on the form. */
export const DEMO_SETS: FieldSet[] = [{id: 1, ownerId: 1, name: 'Kontakt', nameAsSection: true}]

/** How many audiences each of the questions is put to. */
export const DEMO_AUDIENCE_COUNT: Record<number, number> = {1: 2, 2: 2, 3: 1}

/** How the birth date is put to one kind of member. */
function assignment(id: number, role: 'MEMBER' | 'TEAM', readonlyOverride: boolean | null): ProfileFieldAssignment {
  return {
    id,
    fieldId: 2,
    role,
    groupId: null,
    targetKind: 'ROLE',
    position: 0,
    widthOverride: null,
    requiredOverride: null,
    readonlyOverride,
    suggestableOverride: null,
  }
}

/** The birth date put to members, who may not change it, and to the team, who may. */
export function demoAudiences(t: Translate): Audience[] {
  return [
    {target: {role: 'MEMBER', groupId: null}, assignment: assignment(1, 'MEMBER', true), label: t('membersConfig.roles.MEMBER')},
    {target: {role: 'TEAM', groupId: null}, assignment: assignment(2, 'TEAM', false), label: t('membersConfig.roles.TEAM')},
  ]
}

/** A day the given number of days from today, as an expiry date field stores it. */
function inDays(days: number): string {
  const day = new Date()
  day.setDate(day.getDate() + days)
  return `${day.getFullYear()}-${String(day.getMonth() + 1).padStart(2, '0')}-${String(day.getDate()).padStart(2, '0')}`
}

/** Three expiry dates: one far off, one inside the warning window and one already passed. */
export function demoExpiryDates(): string[] {
  return [inDays(400), inDays(20), inDays(-12)]
}

const ENABLED_MODULES: ReadonlySet<StationModule> = new Set<StationModule>([
  StationModule.INVENTORY,
  StationModule.INVENTORY_MOVEMENTS,
  StationModule.INVENTORY_LENDING,
  StationModule.INVENTORY_SELF_CHECKS,
  StationModule.INVENTORY_CHECKS,
  StationModule.INVENTORY_MEMBER_CHECKS,
  StationModule.INVENTORY_CONTAINER_CHECKS,
  StationModule.NEWS,
  StationModule.EVENTS,
  StationModule.ATTENDANCE,
  StationModule.FORMS,
  StationModule.QUIZ,
  StationModule.KNOWLEDGE_BASE,
  StationModule.DOCUMENTS,
  StationModule.FINANCE,
])

/**
 * The modules a typical station has switched off: everything but the everyday ones above, procurement
 * among them, so the help shows a part of the inventory switched off on its own.
 */
export function demoDisabledModules(): ReadonlySet<StationModule> {
  return new Set(STATION_MODULE_OPTIONS.map(option => option.value).filter(module => !ENABLED_MODULES.has(module)))
}
