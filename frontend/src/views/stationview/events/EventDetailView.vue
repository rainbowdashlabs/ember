/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {isRecurringEvent} from '@/api/events'
import {
  CancellationCause,
  type AbsentMemberResponse,
  type AttendanceTemplate,
  type CancellationNotice,
  type EventGroupPartSummary,
  type EventCategory,
  type AppointmentField,
  type ManagedMember,
  type MemberCompletion,
  type RegistrationResponse,
  type StationEvent,
  StationModule,
  StationPermission,
} from '@/api/generated/schema'
import {attendance, events, managedMembers as managedMembersApi, stationMembers, eventGroups} from '@/api'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import EventLinksNote from './eventdetailview/EventLinksNote.vue'
import EventDetailBody from './eventdetailview/EventDetailBody.vue'
import EventGroupFrame from './eventshared/EventGroupFrame.vue'
import EventAnswerDialog from './eventshared/EventAnswerDialog.vue'
import RegistrationSigningStep from './eventshared/RegistrationSigningStep.vue'
import FullDateDialog from './eventshared/FullDateDialog.vue'
import {useEventAnswer} from '@/composables/useEventAnswer'
import {answerableMembers, type AnswerablePerson} from '@/util/eventAnswers'
import {formatTime, formatWeekdayDate, stationDayOf} from '@/util/format'

const {t} = useI18n()
const route = useRoute()
const {
  canManageEvent,
  canManageAttendance,
  isGuardian,
  sessionInfo,
  stationTimezone,
  hasPermission,
  isModuleEnabled,
} = useSession()

const eventId = computed(() => Number(route.params.id))
const currentMemberId = computed(() => sessionInfo.value?.member?.id ?? 0)

const focusedDate = computed(() => {
  const raw = Array.isArray(route.params.date) ? route.params.date[0] : route.params.date
  if (!raw) return null
  return /^\d{4}-\d{2}-\d{2}$/.test(raw) ? raw : null
})

const event = ref<StationEvent | null>(null)

/** Whether the reader runs this appointment: they edit every one, or manage its category. */
const managesEvent = computed(() => event.value !== null && canManageEvent(event.value))
const categories = ref<EventCategory[]>([])
const eventGroupPart = ref<EventGroupPartSummary | null>(null)
const templates = ref<AttendanceTemplate[]>([])
const fields = ref<AppointmentField[]>([])
const reminders = ref<number[]>([])
const absentMembers = ref<AbsentMemberResponse[]>([])
const managedMembers = ref<ManagedMember[]>([])
const allMembers = ref<MemberCompletion[]>([])
const eligibleMembers = ref<Record<number, number[]>>({})
const allMyRegistrations = ref<RegistrationResponse[]>([])
const cancelledDates = ref<CancellationNotice[]>([])

/** The answers given for this appointment on the date being looked at, and no other. */
const myRegistrations = computed(() => allMyRegistrations.value.filter(
    (registration: RegistrationResponse) =>
        registration.eventId === eventId.value && registration.eventDate === effectiveDate.value))

async function reloadMyRegistrations() {
  allMyRegistrations.value = await events.listMyRegistrations().catch(() => [])
}

/**
 * The next date this appointment falls on, as the server names it.
 *
 * <p>Worked out here once, by stepping to the next matching weekday. That is only the rule a weekly
 * appointment keeps: a monthly or quarterly one was sent to the wrong day of the month, and every
 * series read straight past the weeks its station is off and past the date it runs to. The server
 * holds all three rules already, for the feeds and the attendance sheets, so it is asked.
 */
const nextOccurrenceDate = ref<string | null>(null)

/**
 * The single date this view is bound to: the one named in the address where somebody was sent to a
 * particular day, and otherwise the next day the appointment falls on.
 *
 * <p>Every lookup keyed by an occurrence - absences, sign-ups, the gear claimed for it - reads from
 * here, so this is the name the server knows the occurrence by and not the day the reader sees. The
 * server names an occurrence after the day it falls on where the station stands, so that is the
 * clock this asks: reading the day off the stored moment put the page a day ahead of its own
 * sign-ups for every appointment made late in the evening, and reading it off the reader's clock
 * does the same to anybody sitting in another zone.
 *
 * <p>Nothing until the appointment has been read, which is why the body waits for it. A guess made
 * in the meantime would be a day the page then asks its sign-ups under.
 */
const effectiveDate = computed((): string | null => focusedDate.value ?? nextOccurrenceDate.value)

/**
 * Why the date on screen is off, or null while it takes place. A series called off as a whole is off
 * on every date, with the reason given for the series.
 */
const cancellation = computed((): CancellationNotice | null => {
  const ev = event.value
  if (!ev) return null
  if (ev.cancelled) {
    return {date: effectiveDate.value, cause: CancellationCause.MANUAL, reason: ev.cancelReason, cancelledAt: ev.cancelledAt}
  }
  return cancelledDates.value.find(notice => notice.date === effectiveDate.value) ?? null
})

/** Whether the date on screen is already behind the station, which nothing can call off or bring back. */
const datePast = computed(() =>
    !!effectiveDate.value && effectiveDate.value < stationDayOf(new Date(), stationTimezone.value))

/**
 * The day written above a time on this page.
 *
 * <p>A repeating appointment is shown on the occurrence the page is bound to, whose clock is the
 * one it repeats. A one-off is shown on the day its own moment falls on where the station stands,
 * which for its start is the same day {@link effectiveDate} looks its sign-ups up under: the day
 * drawn and the day asked for have to be the one day, or the page reads as though it were showing
 * a date it has nothing for. Its end is read the same way, so one running over several days ends
 * on its last day and not on the one it starts on.
 */
function dayShownFor(iso: string): string {
  const ownDay = stationDayOf(new Date(iso), stationTimezone.value)
  if (!isRecurringEvent(event.value?.eventType)) return ownDay
  return focusedDate.value ?? nextOccurrenceDate.value ?? ownDay
}

function combineDateAndTime(iso: string): string {
  return `${formatWeekdayDate(dayShownFor(iso))}, ${formatTime(iso)}`
}

const startFormatted = computed(() => {
  if (!event.value?.startTime) return ''
  return combineDateAndTime(event.value.startTime)
})

const endFormatted = computed(() => {
  if (!event.value?.endTime) return ''
  return combineDateAndTime(event.value.endTime)
})

/**
 * The appointment's own name at the head of the page, because "Termin" stands over every one of
 * them and is what the tab, the history and a bookmark end up carrying. The word is what stands
 * there until the appointment has arrived, and where it could not be fetched at all.
 */
const pageTitle = computed(() => event.value?.name || t('pages.event-detail.title'))

/**
 * The day the page is bound to, under the name. A repeating appointment is a different page on
 * every date it falls on, all of them called the same thing, so the date is what distinguishes them.
 */
const pageSubtitle = computed(() =>
    formatWeekdayDate(effectiveDate.value) || t('pages.event-detail.subtitle'))

/**
 * Whom the reader may sign up here, themselves and whoever they answer for, narrowed to those the
 * server reports the appointment is open to. It is asked for every reader, not only for guardians: a
 * member the appointment is not open to must not be offered a sign-up the server refuses.
 */
const registrableMembers = computed((): AnswerablePerson[] => answerableMembers(
    eventId.value,
    eligibleMembers.value,
    currentMemberId.value,
    managedMembers.value,
    t('eventsUpcoming.myself')))

const hasManagedMembers = computed(() => managedMembers.value.length > 0)

/** What the event is called a kind of, empty where it is called nothing: the badge then stays away. */
const currentCategoryName = computed(() => {
  const id = event.value?.categoryId
  if (!id) return ''
  return categories.value.find(c => c.id === id)?.name ?? ''
})

const currentTemplateName = computed(() => {
  const id = event.value?.templateId
  if (!id) return t('events.noTemplate')
  return templates.value.find(tmpl => tmpl.id === id)?.name ?? ''
})

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [ev, cats, flds, completions, nextDate, offDates, part] = await Promise.all([
    events.getEvent(eventId.value),
    events.listCategories(),
    events.getEventFields(eventId.value),
    stationMembers.listCompletions().catch(() => []),
    events.getNextDate(eventId.value).catch(() => null),
    events.listCancelledDates(eventId.value).catch(() => []),
    eventGroups.eventGroupOfEvent(eventId.value),
  ])
  event.value = ev
  eventGroupPart.value = part
  cancelledDates.value = offDates
  nextOccurrenceDate.value = nextDate
  categories.value = cats
  fields.value = flds
  allMembers.value = completions
  try { reminders.value = await events.getEventReminders(eventId.value) } catch { reminders.value = [] }
  await reloadMyRegistrations()
  if (hasPermission(StationPermission.EVENT_EDIT) && isModuleEnabled(StationModule.ATTENDANCE)) {
    templates.value = await attendance.listTemplates()
  }
  const [managed, elig] = await Promise.all([
    isGuardian() ? managedMembersApi.listManaged() : Promise.resolve([]),
    events.listEligibleMembers(),
  ])
  managedMembers.value = managed
  eligibleMembers.value = elig
  if ((hasPermission(StationPermission.EVENT_EDIT) || canManageAttendance()) && isRecurringEvent(ev.eventType) && ev.dayOfWeek) {
    await loadAbsences()
  }
})

/**
 * Reads the questions again for the occurrence on screen.
 *
 * <p>Which occurrence that is follows from the appointment, so it is not known when the page first
 * loads, and a question answered per date is answered differently on each of them. Paging to another
 * date therefore has to ask again.
 */
watch(effectiveDate, async date => {
  if (!date) return
  fields.value = await events.getEventFields(eventId.value, date).catch(() => fields.value)
})

async function loadAbsences() {
  if (!effectiveDate.value) return
  try {
    absentMembers.value = await events.listAbsencesForDate(eventId.value, effectiveDate.value)
  } catch { absentMembers.value = [] }
}

const answer = useEventAnswer(currentMemberId, reloadMyRegistrations, failure)

/** Signing up and refusing both need the appointment and the date they are about. */
async function onRegister(people: AnswerablePerson[]) {
  if (!event.value || !effectiveDate.value) return
  await answer.registerFor(event.value, effectiveDate.value, people)
}

async function onDecline(people: AnswerablePerson[]) {
  if (!event.value || !effectiveDate.value) return
  await answer.declineFor(event.value, effectiveDate.value, people)
}

async function onEventCancelled() {
  await reload()
}

function onFieldUpdated(field: AppointmentField) {
  const i = fields.value.findIndex(f => f.id === field.id)
  if (i >= 0) fields.value.splice(i, 1, field)
}
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="pageSubtitle"
  >
    <Spinner v-if="loading" size="lg"/>
    <FailureAlert :failure="failure"/>
    <EventLinksNote v-if="!loading && event" :event-id="eventId"/>
    <EventGroupFrame
        :event-group="loading ? null : eventGroupPart"
        :message="t('eventGroups.signUpThroughEventGroup')"
        :to="eventGroupPart ? {name: 'event-group', params: {eventGroupId: eventGroupPart.eventGroupId}} : undefined">
    <EventDetailBody
        v-if="!loading && event"
        :event="event"
        :event-id="eventId"
        :fields="fields"
        :all-members="allMembers"
        :reminders="reminders"
        :absent-members="absentMembers"
        :focused-date="focusedDate"
        :effective-date="effectiveDate"
        :cancellation="cancellation"
        :date-past="datePast"
        :start-formatted="startFormatted"
        :end-formatted="endFormatted"
        :category-name="currentCategoryName"
        :template-name="currentTemplateName"
        :current-member-id="currentMemberId"
        :registrable-members="registrableMembers"
        :has-managed-members="hasManagedMembers"
        :can-manage-event="managesEvent"
        :can-manage-attendance="canManageAttendance()"
        :has-permission="hasPermission"
        :my-registrations="myRegistrations"
        :registering="answer.registering.value !== null"
        :event-group-part="eventGroupPart !== null"
        :event-group-name="eventGroupPart?.eventGroupName ?? null"
        @cancelled="onEventCancelled"
        @answers-updated="reloadMyRegistrations"
        @field-updated="onFieldUpdated"
        @register="onRegister"
        @decline="onDecline"
        @withdraw="answer.withdrawRegistration"
    />
    </EventGroupFrame>

    <EventAnswerDialog
        :model-value="answer.answerPrompt.value !== null"
        :people="answer.answerPrompt.value?.people ?? []"
        :fields="answer.answerPrompt.value?.fields ?? []"
        :attending="answer.answerPrompt.value?.attending ?? true"
        :busy="!!answer.registering.value"
        @update:model-value="shown => { if (!shown) answer.cancelAnswerPrompt() }"
        @confirm="answer.confirmAnswerPrompt"
    />
    <RegistrationSigningStep v-if="answer.signingStep.value" :model-value="true" :step="answer.signingStep.value"
                             @update:model-value="shown => { if (!shown) answer.closeSigningStep() }"/>
    <FullDateDialog :question="answer.fullDateQuestion.value" @answer="answer.answerFullDate"/>
  </ViewContent>
</template>
