/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import type {AttendanceStatus, SheetOptions} from '@/api/attendance'
import type {
  AttendanceEntry,
  AttendanceSession,
  AttendanceSessionField,
  AttendanceTemplateField,
  MemberGroup,
  MemberWithName,
  SessionAudience,
} from '@/api/generated/schema'
import {StationPermission} from '@/api/generated/schema'
import {attendance, events, memberGroups, stationMembers} from '@/api'
import {useSession} from '@/composables/useSession'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import ExportSheetModal from './sessionview/ExportSheetModal.vue'
import {useSessionMeta} from './sessionview/useSessionMeta'
import {useCheckMode, type CheckRow} from './sessionview/useCheckMode'
import {useSessionFields} from './sessionview/useSessionFields'
import {useSessionNotes} from './sessionview/useSessionNotes'
import SessionContent from './sessionview/SessionContent.vue'
import {provideSheetExtraTime} from './sessionview/useSheetExtraTime'
import {buildMemberSections, type MemberSection} from './sessionview/memberSections'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {presentFile} from '@/util/documentFile'
import {useSessionEventLink} from './sessionview/useSessionEventLink'
import {formatWeekdayDate, localInputToInstant, timeOnDayOf} from '@/util/format'
import {reportCaughtError} from '@/util/devErrorReporter'
import {describeFailure} from '@/util/failure'

const {t, locale} = useI18n()
const route = useRoute()
const router = useRouter()
const {loaded, hasPermission, sessionInfo} = useSession()

const canManage = computed(() => hasPermission(StationPermission.ATTENDANCE_MANAGER))

/**
 * Whether the sheet is closed. Decided by the backend, which owns the span and the two moments that
 * can override it, so the rule is not written down a second time here where it could drift.
 */
const locked = ref(false)

const canEdit = computed(() => hasPermission(StationPermission.ATTENDANCE_EDIT) && !locked.value)

/**
 * Seeing that a swap is waiting and being allowed to move it on are different rights, and so are
 * seeing a found item and signing it over. The server already leaves out what may not be seen; these
 * decide whether the button beside it is offered.
 */
const canManageSwap = computed(() => hasPermission(StationPermission.INVENTORY_MOVEMENTS))
const canSignOffFound = computed(() => hasPermission(StationPermission.LOST_AND_FOUND_MANAGE))

const sessionId = computed(() => Number(route.params.id))

const session = ref<AttendanceSession | null>(null)
const sessionFields = ref<AttendanceSessionField[]>([])
const templateFields = ref<AttendanceTemplateField[]>([])
/** Whom the sheet expects, as the backend decides it: what it was started with, or its template's. */
const audience = ref<SessionAudience>({userTypes: [], groupIds: []})
const entries = ref<AttendanceEntry[]>([])
const extraTime = provideSheetExtraTime(sessionId, canEdit)
watch(() => entries.value.map(entry => entry.id).join(','), () => extraTime.reload())
const allMembers = ref<MemberWithName[]>([])
const groups = ref<MemberGroup[]>([])
const groupMembers = ref<Map<number, MemberWithName[]>>(new Map())

const selectedMemberId = ref('')

const eventName = ref('')
const eventStartTime = ref<string | null>(null)
const eventEndTime = ref<string | null>(null)

/**
 * What the sheet is called at the head of the page: its own title where somebody gave it one, and
 * otherwise the appointment it was opened for. "Anwesenheit" stands over every sheet of the
 * station, which is no help to a reader with several of them open, a history or a bookmark.
 */
const pageTitle = computed(() =>
    session.value?.title?.trim() || eventName.value || t('pages.attendance-session.title'))

/**
 * The day the sheet was taken on, under its name. A repeating appointment has a sheet per date,
 * and they are all called the same thing.
 */
const pageSubtitle = computed(() =>
    formatWeekdayDate(session.value?.startTime) || t('pages.attendance-session.subtitle'))

/** Whether the sheet runs into another day, which is when every time it shows needs its date. */
const spansDays = computed(() => {
  const start = session.value?.startTime
  const end = session.value?.endTime
  if (!start || !end) return false
  return new Date(start).toDateString() !== new Date(end).toDateString()
})

const {loading, failure, reload: loadData} = useAsyncLoader(async () => {
  const [detail, members, allGroups] = await Promise.all([
    attendance.getSession(sessionId.value),
    stationMembers.listMembers(true),
    memberGroups.listGroups(),
  ])
  await loadNotes()
  session.value = detail.session ?? null
  sessionFields.value = detail.fields ?? []
  entries.value = detail.entries ?? []
  locked.value = detail.locked ?? false
  audience.value = detail.audience ?? {userTypes: [], groupIds: []}
  allMembers.value = members
  groups.value = allGroups

  if (session.value) {
    await loadSheetFields(detail.templateFields ?? [])
    await loadEventContext(session.value.eventId ?? null)
  }

  initFieldValues(sessionFields.value)
}, {autoLoad: false})
loading.value = true

const {
  setSessionStartTime,
  setSessionEndTime,
  setSessionTitle,
  setCountedHours,
  setBillAllCaregivers,
  takeEventTimes,
} = useSessionMeta(sessionId, session, failure)
/**
 * Every name on the sheet that is still open, in the order the sheet reads.
 *
 * <p>A member the template expects who has no entry yet belongs here as much as one whose entry shows
 * nothing: both are names nobody has decided about, and leaving the first kind out is what emptied
 * the walk and took its button off the screen.
 */
const openRows = computed((): CheckRow[] => {
  const rows: CheckRow[] = []
  for (const section of memberSections.value) {
    for (const member of section.members) {
      const entry = entries.value.find(e => e.memberId === member.id)
      if (!entry) rows.push({memberId: member.id, entryId: null})
      else if (entry.status === 'UNCONFIRMED') rows.push({memberId: member.id, entryId: entry.id})
    }
  }
  return rows
})

const {checkMode, checkIndex, currentCheckRow, startCheckMode, checkSetStatus, skipCheck} = useCheckMode(openRows, markRow)
const {fieldValues, parseFieldConfig, onFieldUpdate, setFieldMemberIds, initFieldValues} = useSessionFields(sessionId, templateFields, entries, failure)

const memberSections = computed((): MemberSection[] => buildMemberSections({
  audience: audience.value,
  groups: groups.value,
  groupMembers: groupMembers.value,
  allMembers: allMembers.value,
  entries: entries.value,
  locale: locale.value,
}))

function getMemberName(memberId: number): string {
  const m = allMembers.value.find(mm => mm.id === memberId)
  return m?.name ?? m?.email ?? `#${memberId}`
}

function getMemberIdentity(memberId: number) {
  return allMembers.value.find(mm => mm.id === memberId)?.identity ?? null
}

function referencedGroupIds(fields: AttendanceTemplateField[]): Set<number> {
  const groupIds = new Set<number>(audience.value.groupIds)
  for (const field of fields) {
    const cfg = parseFieldConfig(field.config)
    if (cfg.groupId) groupIds.add(cfg.groupId)
  }
  return groupIds
}

async function loadGroupMembers(fields: AttendanceTemplateField[]): Promise<Map<number, MemberWithName[]>> {
  const byGroup = new Map<number, MemberWithName[]>()
  for (const groupId of referencedGroupIds(fields)) {
    try {
      byGroup.set(groupId, await memberGroups.getGroupMembers(groupId))
    } catch (e) {
      reportCaughtError(e, 'attendance group member listing')
    }
  }
  return byGroup
}

/**
 * The fields the sheet shows, as the sheet itself names them: the template's fields in use and the
 * deleted ones this sheet answered, so an answer never disappears with its field.
 */
async function loadSheetFields(fields: AttendanceTemplateField[]) {
  templateFields.value = fields
  groupMembers.value = await loadGroupMembers(fields)
}

/**
 * The appointment behind the sheet: what it is called, and when it runs so the sheet can offer its
 * times back.
 *
 * <p>The times are only for the offer: the sheet's own times are what count from the moment it was
 * made, and an appointment that moves afterwards leaves the sheet where it is.
 */
async function loadEventContext(eventId: number | null) {
  eventName.value = ''
  eventStartTime.value = null
  eventEndTime.value = null
  if (!eventId) return
  try {
    const event = await events.getEvent(eventId)
    eventName.value = event.name ?? ''
    eventStartTime.value = event.startTime ?? null
    eventEndTime.value = event.endTime ?? null
  } catch (e) {
    reportCaughtError(e, 'attendance sheet appointment')
  }
}


/**
 * Doing something to the sheet and then reading it back, which are two things and not one.
 *
 * <p>Every one of these wrote a mark and then fetched the sheet again inside the same attempt, so a
 * mark that really was recorded, followed by a read that failed, showed that the mark had failed. On an
 * attendance sheet that is the costly direction to get wrong: the reader marks the same person a
 * second time, or worse, writes down on paper that somebody was absent.
 *
 * @param change what to do
 * @param after  how to read the sheet back, where fetching the entries is not the whole of it
 */
async function act(change: () => Promise<unknown>, after: () => Promise<unknown> = refreshEntries) {
  failure.value = null
  try {
    await change()
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  try {
    await after()
  } catch (e) {
    failure.value = {...describeFailure(e, t), message: t('failure.staleAfterAction')}
  }
}

async function refreshEntries() {
  const detail = await attendance.getSession(sessionId.value)
  entries.value = detail.entries ?? []
}

/**
 * The whole sheet again, for changes that alter more than its entries. Fetching it keeps its own
 * failure rather than letting one out, so the sentence is corrected here instead.
 */
async function refreshSheet() {
  await loadData()
  if (failure.value) {
    failure.value = {...failure.value, message: t('failure.staleAfterAction')}
  }
}

async function addMember() {
  if (!selectedMemberId.value) return
  const memberId = Number(selectedMemberId.value)
  await act(
      async () => { entries.value = await attendance.createEntry(sessionId.value, {memberId}) },
      () => { selectedMemberId.value = ''; return Promise.resolve() },
  )
}

/**
 * Marks one name of the walk, writing its entry first where the sheet has none.
 *
 * <p>Somebody expected but never entered has nothing to mark against, so the mark itself is what puts
 * them on the sheet. Nothing is written for a name that is only passed over.
 */
async function markRow(row: CheckRow, status: AttendanceStatus) {
  if (row.entryId != null) {
    await setStatus(row.entryId, status)
    return
  }
  await act(async () => {
    entries.value = await attendance.createEntry(sessionId.value, {memberId: row.memberId})
    const created = entries.value.find(e => e.memberId === row.memberId)
    if (created) await attendance.updateEntryStatus(created.id, status)
  })
}

async function setStatus(entryId: number, status: AttendanceStatus) {
  await act(() => attendance.updateEntryStatus(entryId, status))
}

/**
 * The moment a member's field stands for.
 *
 * <p>A sheet over several days is written whole, day and time together. A sheet over one day is
 * written as a time alone, and that time belongs to the day the sheet runs on: reading it onto today
 * is what once moved an arrival written on an older sheet forward by however long ago it was, and
 * every hour counted from it with it.
 */
function momentOnSheet(value: string): string {
  if (!value) return ''
  return value.includes('T') ? localInputToInstant(value) : timeOnDayOf(session.value?.startTime, value)
}

async function setCheckIn(entryId: number, time: string) {
  const moment = momentOnSheet(time)
  await act(() => (moment ? attendance.checkIn(entryId, {time: moment}) : Promise.resolve()))
}

async function setCheckOut(entryId: number, time: string) {
  const moment = momentOnSheet(time)
  await act(() => (moment ? attendance.checkOut(entryId, {time: moment}) : Promise.resolve()))
}

async function resetEntryTimes(entryId: number) {
  await act(() => attendance.resetTimes(entryId))
}

async function syncFromEvent() {
  await act(
      async () => { entries.value = await attendance.syncFromEvent(sessionId.value) },
      () => Promise.resolve(),
  )
}

const {memberNotes, loadNotes, moveSwap, dropSwap, signOffFound} = useSessionNotes(sessionId, failure)

async function unlockSession() {
  await act(() => attendance.unlockSession(sessionId.value), refreshSheet)
}

async function lockSession() {
  await act(() => attendance.lockSession(sessionId.value), refreshSheet)
}

const showExportOptions = ref(false)

const {running: exporting, run: exportSheet} = useAsyncAction(async (options: SheetOptions) => {
  failure.value = null
  try {
    await presentFile(await attendance.exportPdf(sessionId.value, options))
    showExportOptions.value = false
  } catch (e) {
    failure.value = {...describeFailure(e, t), message: t('attendanceSession.exportFailed')}
  }
})

function goBack() {
  router.push({name: 'attendance-past'})
}

const {openEvent} = useSessionEventLink(session)

/**
 * Throws the whole attendance away, once it has been asked about or at once while shift is held.
 *
 * <p>Everything taken on it goes with it, which is why it is asked about: a sheet opened for the
 * wrong appointment is undone here, and one filled in for the right one is not.
 */
const {show: showDeleteConfirm, request: requestRemoveSession, confirm: removeSession} = useConfirmAction<true>({
  onConfirm: async () => {
    failure.value = null
    await attendance.deleteSession(sessionId.value)
  },
  onSuccess: () => { void router.push({name: 'attendance-past'}) },
  failure,
})

onMounted(() => {
  if (loaded.value) loadData()
})

watch(loaded, (isLoaded) => {
  if (isLoaded && loading.value) loadData()
})
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="pageSubtitle"
  >
    <SessionContent
        v-model:selected-member-id="selectedMemberId"
        :loading="loading"
        :failure="failure"
        :session="session"
        :can-edit="canEdit"
        :locked="locked"
        :can-manage="canManage"
        :member-notes="memberNotes"
        :can-manage-swap="canManageSwap"
        :can-sign-off-found="canSignOffFound"
        :check-mode="checkMode"
        :check-index="checkIndex"
        :open-rows="openRows"
        :current-check-row="currentCheckRow"
        :current-member-name="currentCheckRow ? getMemberName(currentCheckRow.memberId) : ''"
        :current-member-identity="currentCheckRow ? getMemberIdentity(currentCheckRow.memberId) : null"
        :template-fields="templateFields"
        :field-values="fieldValues"
        :group-members="groupMembers"
        :all-members="allMembers"
        :entries="entries"
        :member-sections="memberSections"
        :event-start-time="eventStartTime"
        :event-end-time="eventEndTime"
        :spans-days="spansDays"
        @back="goBack"
        @open-event="openEvent"
        @export="showExportOptions = true"
        @sync="syncFromEvent"
        @start-check-mode="startCheckMode"
        @remove="requestRemoveSession(true)"
        @update-title="setSessionTitle"
        @update-start-time="setSessionStartTime"
        @update-end-time="setSessionEndTime"
        @update-counted-hours="setCountedHours"
        @update-bill-all-caregivers="setBillAllCaregivers"
        @take-event-times="takeEventTimes"
        @check-set-status="checkSetStatus"
        @skip-check="skipCheck"
        @end-check-mode="checkMode = false"
        @field-update="onFieldUpdate"
        @field-member-ids="setFieldMemberIds"
        @set-status="setStatus"
        @enter="(memberId, status) => markRow({memberId, entryId: null}, status)"
        @unlock="unlockSession"
        @lock="lockSession"
        @move-swap="moveSwap"
        @drop-swap="dropSwap"
        @sign-off-found="signOffFound"
        @check-in="setCheckIn"
        @check-out="setCheckOut"
        @reset-times="resetEntryTimes"
        @add-member="addMember"
        @time-rules-changed="extraTime.reload()"
    />

    <ExportSheetModal
        v-model="showExportOptions"
        :exporting="exporting"
        :session-title="session?.title ?? ''"
        :shows-instance-url="!sessionInfo?.pdfHidesInstanceUrl"
        @export="exportSheet"
    />

    <ConfirmDeleteModal
        v-model="showDeleteConfirm"
        :message="t('attendanceSession.deleteConfirm')"
        @confirm="removeSession"
    />
  </ViewContent>
</template>
