/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import EventCancelModal from './EventCancelModal.vue'
import EventCancellationBanner from './EventCancellationBanner.vue'
import EventRegistrationsTab from './EventRegistrationsTab.vue'
import EventProbeVisitors from './EventProbeVisitors.vue'
import EventDetailHeader from './EventDetailHeader.vue'
import EventInfoTab from './EventInfoTab.vue'
import EventEquipmentTab from './EventEquipmentTab.vue'
import EventAttendanceTab from './EventAttendanceTab.vue'
import {detailTabs, showsAttendanceTab, type DetailTabFacts, type DetailTabKey} from './detailTabs'
import EventRegistrationActions from '../eventshared/EventRegistrationActions.vue'
import RegistrationFieldsModal from '../eventshared/RegistrationFieldsModal.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {isRecurringEvent} from '@/api/events'
import type {
  AbsentMemberResponse,
  CancellationNotice,
  AppointmentField,
  EventRegistrationFieldValue,
  EventRegistrationField,
  RegistrationResponse,
  StationEvent,
} from '@/api/generated/schema'
import {attendance, events} from '@/api'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {DeadlineKind, StationModule, StationPermission} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import {formatDateTime} from '@/util/format'
import {hasPassed} from '../eventshared/registrationDeadline'
import {localAnswers, type AnswerablePerson} from '@/util/eventAnswers'
import {placesFromResponse, placesLabel, signUpQueues, type Places} from '@/util/eventPlaces'
import {useSession} from '@/composables/useSession'

const props = defineProps<{
  /** Whether the appointment is a part of an event group, whose sign-up goes through the event group. */
  eventGroupPart?: boolean
  /** The event group the appointment is a part of, which deleting it leaves. */
  eventGroupName?: string | null
  event: StationEvent
  eventId: number
  fields: AppointmentField[]
  allMembers: MemberLike[]
  reminders: number[]
  absentMembers: AbsentMemberResponse[]
  focusedDate: string | null
  effectiveDate: string | null
  /** Why the date on screen is off, null while it takes place. */
  cancellation: CancellationNotice | null
  /** Whether the date on screen is already behind the station. */
  datePast: boolean
  startFormatted: string
  endFormatted: string
  categoryName: string
  templateName: string
  currentMemberId: number
  registrableMembers: AnswerablePerson[]
  hasManagedMembers: boolean
  canManageEvent: boolean
  canManageAttendance: boolean
  hasPermission: (perm: string) => boolean
  /** The reader's own answers to this date, and those of anybody they answer for. */
  myRegistrations: RegistrationResponse[]
  registering: boolean
}>()

const emit = defineEmits<{
  cancelled: []
  'answers-updated': []
  'field-updated': [field: AppointmentField]
  register: [people: AnswerablePerson[]]
  decline: [people: AnswerablePerson[]]
  withdraw: [registrationId: number]
}>()

/**
 * Who the station has today. Read from the same list the info tab names people from, which holds
 * current members only, so anybody who has since left is absent from it by construction.
 */
const currentMemberIds = computed(() => props.allMembers.map(member => member.id))

const {t} = useI18n()
const {isModuleEnabled, stationTimezone} = useSession()
const router = useRouter()

/**
 * The sheet this occurrence already has, looked up again whenever the page turns to another one.
 *
 * <p>A repeating appointment has a sheet per date, so the day decides: the menu offers to open the
 * date's own sheet where there is one, and to take it where there is not.
 */
const attendanceSessionId = ref<number | null>(null)

/**
 * Whether a sheet could be taken for the date on screen.
 *
 * <p>Any date it has, and not only today's. A sheet is written up after the fact as often as during
 * it, and one prepared before an appointment is how somebody walks in with the list already
 * printed; offering it on today alone left both with no way in at all.
 */
const canTakeAttendance = computed(() =>
    props.canManageAttendance && props.event.templateId != null && props.effectiveDate != null)

watch(() => [props.eventId, props.effectiveDate] as const, async () => {
  attendanceSessionId.value = null
  if (!props.canManageAttendance || !props.effectiveDate) return
  try {
    const sheet = await attendance.getSessionForEvent(props.eventId, props.effectiveDate)
    attendanceSessionId.value = sheet?.id ?? null
  } catch {
    attendanceSessionId.value = null
  }
}, {immediate: true})

/**
 * Opens the date's own sheet, or the page that takes it where there is none yet. The day travels
 * along, or the sheet is written for whichever day the button happened to be pressed.
 */
function toAttendance() {
  if (attendanceSessionId.value) {
    router.push({name: 'attendance-session', params: {id: attendanceSessionId.value}})
    return
  }
  const query: Record<string, string> = {
    templateId: String(props.event.templateId),
    eventId: String(props.eventId),
  }
  if (props.effectiveDate) query.date = props.effectiveDate
  router.push({name: 'attendance-new', query})
}

/**
 * The questions the appointment asks of whoever registers, which is what makes an answer worth
 * opening again. Read here rather than in the sign-up list, because this block offers to correct an
 * answer long after it was given.
 */
const registrationFields = ref<EventRegistrationField[]>([])

onMounted(async () => {
  if (!props.event.requiresRegistration) return
  registrationFields.value = await events.listRegistrationFields(props.eventId).catch(() => [])
})

const answers = computed(() =>
    localAnswers(props.registrableMembers, props.myRegistrations, registrationFields.value.length > 0))

/**
 * How the places of the date stand, as the server counts them with partners' members included.
 * Null where the appointment limits nothing or the date is not known.
 */
const places = ref<Places | null>(null)

/** Reads the places of the date on screen again; an answer for a date already left is dropped. */
async function loadPlaces() {
  const date = props.effectiveDate
  if (!date || !props.event.registrationLimit) {
    places.value = null
    return
  }
  const loaded = await events.getPlaces(props.eventId, date).then(placesFromResponse).catch(() => null)
  if (date === props.effectiveDate) places.value = loaded
}

watch(() => [props.eventId, props.effectiveDate, props.event.registrationLimit, props.myRegistrations] as const,
    loadPlaces, {immediate: true})

/** Whether signing up now puts somebody on the waiting list rather than giving them a place. */
const joinsQueue = computed(() => signUpQueues(places.value, !!props.event.requiresConfirmation))

/**
 * When sign-up for the date on screen closes, as the server works it out, or for the date it would
 * show while none is chosen yet. Null where sign-up does not close.
 */
const closesAt = ref<string | null>(null)

/**
 * Until when a member takes back their own confirmed place on the date on screen, an event group's for a part of
 * one. Null where they may always.
 */
const withdrawalClosesAt = ref<string | null>(null)

/** Whether the server has answered for the date on screen, before which nothing offers an answer. */
const closesAtKnown = ref(false)

/**
 * Asks the server when the date on screen closes; an answer for a date already left is dropped.
 * Where the server cannot be asked, a fixed deadline still shows when, and a relative one counts as open.
 */
async function loadClosesAt() {
  const date = props.effectiveDate
  closesAtKnown.value = false
  const [deadlines, withdrawal] = await Promise.all([
    events.getDateDeadlines(props.eventId, date).catch(() => null),
    date ? events.getWithdrawalDeadline({kind: 'event', id: props.eventId}, date).catch(() => null) : Promise.resolve(null),
  ])
  if (date !== props.effectiveDate) return
  withdrawalClosesAt.value = withdrawal?.closesAt ?? null
  const rule = props.event.registrationDeadline
  closesAt.value = deadlines ? deadlines.registrationClosesAt : rule.kind === DeadlineKind.FIXED ? rule.at : null
  closesAtKnown.value = true
}

watch(() => [props.eventId, props.effectiveDate, props.event.registrationDeadline] as const,
    loadClosesAt, {immediate: true})

/**
 * Whether an answer can still be given at all, which is the same rule the buttons follow: an
 * appointment that has to be signed up for stops taking answers at its deadline.
 */
const stillTakingAnswers = computed(() => !props.event.requiresRegistration || !hasPassed(closesAt.value))

/**
 * Whether the block is worth drawing at all.
 *
 * <p>An answer to show, or one that can still be given. Where the appointment is open to nobody in
 * the household it stays, because the block is then the one place showing why: an empty box is what
 * this used to be on a date whose deadline had passed with nobody having answered. Until the server
 * has reported when sign-up closes, an appointment that needs sign-up shows no block at all, so no button
 * appears open only to vanish a moment later.
 */
const showAnswerBlock = computed(() => {
  if (props.eventGroupPart) return false
  if (props.event.requiresRegistration && !closesAtKnown.value) return false
  if (!props.effectiveDate || props.cancellation) return false
  if (answers.value.length > 0) return true
  if (props.registrableMembers.length === 0) return true
  return stillTakingAnswers.value
})

const updatingRegistration = ref<RegistrationResponse | null>(null)
const showUpdateAnswers = ref(false)

/** Opens the answers of one registration, prefilled with what was given. */
function updateAnswers(registrationId: number) {
  const registration = props.myRegistrations.find(entry => entry.id === registrationId)
  if (!registration) return
  updatingRegistration.value = registration
  showUpdateAnswers.value = true
}

const {running: savingAnswers, failure: answersFailure, run: saveAnswers} = useAsyncAction(
    async (values: EventRegistrationFieldValue[]) => {
      const registration = updatingRegistration.value
      if (!registration) return
      await events.updateRegistrationFieldValues(registration.id, values)
      showUpdateAnswers.value = false
      updatingRegistration.value = null
      emit('answers-updated')
    })

const activeTab = ref<DetailTabKey>('info')

/**
 * Whether what the appointment needs can be read at all. The gear lives in the inventory, so a
 * station that has switched it off has nothing to show, and somebody who may not read it is refused
 * by the server: either way the tab would only stand for an answer nobody can get.
 *
 * <p>Two rights open it, as they do at the server: keeping the inventory, and reading what an event
 * keeps internal. Somebody who helps run the appointments but keeps no gear holds only the second.
 */
const canReadEquipment = computed(() =>
    isModuleEnabled(StationModule.INVENTORY)
    && (props.hasPermission(StationPermission.INVENTORY_READ)
        || props.hasPermission(StationPermission.EVENT_INTERNAL)))

/**
 * Whether what is missing can be asked for, which is a right over the gear rather than over the
 * appointment. Somebody who only reads what an event keeps internal is shown what it needs and is not
 * offered a button landing them on a page that refuses them.
 */
const canBorrowGear = computed(() => props.hasPermission(StationPermission.INVENTORY_LENDING_REQUEST))

/** What decides the tabs of the page, read off the appointment, the reader and the date on screen. */
const tabFacts = computed<DetailTabFacts>(() => ({
  requiresRegistration: props.event.requiresRegistration,
  canManageAttendance: props.canManageAttendance,
  hasAttendanceTemplate: props.event.templateId != null,
  hasDate: props.effectiveDate != null,
  attendanceSessionId: attendanceSessionId.value,
  cancelled: !!props.cancellation,
  canReadEquipment: canReadEquipment.value,
}))

const showsAttendance = computed(() => showsAttendanceTab(tabFacts.value))

const tabs = computed(() => detailTabs(tabFacts.value, t))

watch(tabs, entries => {
  if (!entries.some(entry => entry.key === activeTab.value)) activeTab.value = 'info'
})

/**
 * Which cancellation the dialog is open for: the date on screen, the whole series, or none. The
 * dialog is given the date, or null for the series.
 */
const cancelling = ref<'date' | 'series' | null>(null)
const cancelDate = computed(() => cancelling.value === 'date' ? props.effectiveDate : null)

function onCancelled() {
  cancelling.value = null
  emit('cancelled')
}

const {failure: restoreFailure, run: restoreDate} = useAsyncAction(async () => {
  if (!props.effectiveDate) return
  await events.restoreEventDate(props.eventId, props.effectiveDate)
  emit('cancelled')
})
</script>

<template>
  <div class="space-y-6">
    <EventCancellationBanner
        v-if="cancellation"
        :cancellation="cancellation"
        :series-cancelled="!!event.cancelled"
    />
    <FailureAlert :failure="restoreFailure"/>

    <EventDetailHeader
        :event="event"
        :can-manage-event="canManageEvent"
        :can-create-events="canManageEvent"
        :can-write-news="hasPermission(StationPermission.NEWS_EDIT)"
        :effective-date="effectiveDate"
        :date-cancelled="!!cancellation"
        :date-past="datePast"
        :category-name="categoryName"
        :attendance-session-id="attendanceSessionId"
        :can-take-attendance="canTakeAttendance && !cancellation"
        :event-group-name="eventGroupName"
        @cancel-date="cancelling = 'date'"
        @cancel-series="cancelling = 'series'"
        @restore-date="restoreDate"
        @attendance="toAttendance"
    />

    <div v-if="event.requiresRegistration" class="flex flex-wrap gap-3 text-sm">
      <SuccessBadge>{{ t('events.requiresRegistration') }}</SuccessBadge>
      <InfoBadge v-if="event.requiresConfirmation">{{ t('events.requiresConfirmation') }}</InfoBadge>
      <span v-if="closesAt" class="text-(--text-muted)" data-testid="event-closes-at">{{ t('events.registrationDeadline') }}: {{ formatDateTime(closesAt, stationTimezone) }}</span>
      <span v-if="withdrawalClosesAt" class="text-(--text-muted)" data-testid="event-withdrawal-closes-at">{{ t('events.withdrawalDeadline') }}: {{ formatDateTime(withdrawalClosesAt, stationTimezone) }}</span>
      <span v-if="places" class="text-(--text-muted)" data-testid="event-places">{{ placesLabel(places, t) }}</span>
      <span v-if="event.minRegistrations" class="text-(--text-muted)">{{ t('events.minRegistrations') }}: {{ event.minRegistrations }}</span>
      <span v-if="event.minRegistrations && event.thresholdDays != null" class="text-(--text-muted)">{{ t('events.thresholdDays') }}: {{ t('events.thresholdDaysValue', {days: event.thresholdDays}) }}</span>
    </div>

    <NeutralContainer v-if="showAnswerBlock" class="space-y-2" data-testid="your-answer">
      <SubHeader>{{ t('eventDetail.yourAnswer') }}</SubHeader>
      <EventRegistrationActions
          :people="registrableMembers"
          :answers="answers"
          :requires-registration="!!event.requiresRegistration"
          :closes-at="closesAt"
          :withdrawal-closes-at="withdrawalClosesAt"
          :has-managed-members="hasManagedMembers"
          :registering="registering"
          :sign-up-queues="joinsQueue"
          :past="datePast"
          @register="people => emit('register', people)"
          @decline="people => emit('decline', people)"
          @withdraw="registrationId => emit('withdraw', registrationId)"
          @update="registrationId => updateAnswers(registrationId)"
      />
    </NeutralContainer>

    <RegistrationFieldsModal
        v-model="showUpdateAnswers"
        :fields="registrationFields"
        :values="updatingRegistration?.fields"
        :title="t('eventDetail.updateAnswer')"
        :confirm-label="t('common.save')"
        :busy="savingAnswers"
        :failure="answersFailure"
        @confirm="saveAnswers"
    />

    <div v-if="reminders.length > 0" class="flex flex-wrap gap-2 text-sm">
      <span class="text-(--text-muted)">{{ t('eventEdit.reminders') }}:</span>
      <InfoBadge v-for="days in reminders" :key="days">{{ days }} {{ t('eventEdit.daysBefore') }}</InfoBadge>
    </div>

    <EventProbeVisitors
        v-if="effectiveDate && hasPermission(StationPermission.WAITLIST_READ)"
        :event-id="eventId"
        :date="effectiveDate"
    />

    <TabBar v-model="activeTab" :tabs="tabs" linked/>

    <EventInfoTab
        v-if="activeTab === 'info'"
        :event="event"
        :event-id="eventId"
        :fields="fields"
        :all-members="allMembers"
        :current-member-id="currentMemberId"
        :absent-members="absentMembers"
        :focused-date="focusedDate"
        :effective-date="effectiveDate"
        :start-formatted="startFormatted"
        :end-formatted="endFormatted"
        :template-name="templateName"
        :can-manage-event="canManageEvent"
        :can-manage-attendance="canManageAttendance"
        :has-permission="hasPermission"
        @field-updated="(f) => emit('field-updated', f)"
    />

    <EventRegistrationsTab
        v-show="activeTab === 'registrations'"
        :event-group-part="eventGroupPart"
        :event="event"
        :event-id="eventId"
        :current-member-id="currentMemberId"
        :registrable-members="registrableMembers"
        :has-managed-members="hasManagedMembers"
        :effective-date="effectiveDate"
        :current-member-ids="currentMemberIds"
        :date-past="datePast"
        :date-places="places"
        @changed="loadPlaces"
    />

    <EventAttendanceTab
        v-if="activeTab === 'attendance' && showsAttendance"
        :attendance-session-id="attendanceSessionId"
        @attendance="toAttendance"
    />

    <EventEquipmentTab
        v-if="activeTab === 'equipment' && canReadEquipment"
        :event-id="eventId"
        :effective-date="effectiveDate"
        :recurring="isRecurringEvent(event.eventType)"
        :can-edit="canManageEvent"
        :can-borrow="canBorrowGear"
    />

    <EventCancelModal
        :show="cancelling !== null"
        :event-id="event.id"
        :date="cancelDate"
        @close="cancelling = null"
        @cancelled="onCancelled"
    />
  </div>
</template>
