/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import EditButton from '@/components/button/EditButton.vue'
import MemberName from '@/components/avatar/MemberName.vue'
import MutedText from '@/components/typography/MutedText.vue'
import RegistrationsPanelHeader from './RegistrationsPanelHeader.vue'
import RegistrationStatsTable from './RegistrationStatsTable.vue'
import RegistrationFieldAnswers from './RegistrationFieldAnswers.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {userTypesOf, type MemberOption} from '@/components/input/select/memberOption'
import {useMemberPick} from '@/composables/useMemberPick'
import {RegistrationStatus} from '@/api/generated/schema'
import type {
  EventRegistrationField,
  RegistrationResponse,
  RegistrationStatsResponse,
  SignUpPaymentState,
  StationEvent,
} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {formatDateTime} from '@/util/format'
import {answerTotals, saysNotComing} from '@/util/eventAnswers'
import ConfirmedRegistrationsTable from './ConfirmedRegistrationsTable.vue'
import {queueableByAge, type StatusGroup} from './registrationGroups'
import QueueSection from '../eventshared/QueueSection.vue'
import {placesLabel, type Places} from '@/util/eventPlaces'
import type {QueueEntry} from '@/util/registrationQueue'
import WithdrawnAgreementsNotice from './WithdrawnAgreementsNotice.vue'
import SignUpPaymentBadge from '@/components/finance/SignUpPaymentBadge.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {useSignUpPayments} from '@/composables/useSignUpPayments'

const props = defineProps<{
  /** Whether the appointment is a part of an event group, whose sign-ups are decided on the event group. */
  eventGroupPart?: boolean
  event: StationEvent
  registrations: RegistrationResponse[]
  pendingRegistrations: RegistrationResponse[]
  nonPendingRegistrations: StatusGroup[]
  registrationStats: RegistrationStatsResponse[]
  unregisteredMembers: MemberOption[]
  registrationFields?: EventRegistrationField[]
  /** The date in view, which is the one a table of who is coming is drawn for. */
  effectiveDate?: string | null
  /** How the places of the date stand, null where the appointment limits nothing. */
  places?: Places | null
  /** Everybody waiting for a place on the date, first in line first, partners' members included. */
  queue?: QueueEntry[]
  /** Whether a partner decides about its own people, whose rows on the waiting list then offer nothing. */
  partnerDecides?: (partnerId: number) => boolean
  /** Whether an action on the list is under way. */
  busy?: boolean
}>()

/**
 * Whether the confirmed sign-ups are shown as a table rather than as the cards they have always been.
 *
 * <p>Held here because this panel owns that block: the cards and the table are two ways of drawing
 * the same people, and nothing above needs to know which is on screen.
 */
const confirmedAsTable = ref(false)

/** How far each accepted sign-up of the date paid its fees, for whoever handles the registrations. */
const {payments, failure: paymentsFailure} = useSignUpPayments(() => props.event, () => props.effectiveDate ?? null, () => props.registrations.length)

/** How far an accepted sign-up paid the fee of the date, or nothing for any other sign-up or one without a fee. */
function paymentOf(registration: RegistrationResponse): SignUpPaymentState | undefined {
  return registration.status === RegistrationStatus.ACCEPTED ? payments.value.get(registration.memberId) : undefined
}

const {t} = useI18n()
const {canManageEvent, canHandleSignUps, canSignUpOthers} = useSession()

const fields = computed(() => props.registrationFields ?? [])

/** Whoever runs the event sees every answer and the totals; everyone else sees the list columns. */
const runsEvent = computed(() => canManageEvent(props.event))

/** Whether the reader handles the sign-ups of this appointment: every sign-up, or those of its category. */
const handlesSignUps = computed(() => canHandleSignUps(props.event))

/** Whether the reader signs somebody else up for this appointment, not only decides its sign-ups. */
const signsUpOthers = computed(() => canSignUpOthers(props.event))

/**
 * Whether the reader may put somebody on the list themselves.
 *
 * <p>Which is also what keeps the panel on screen while the list is still empty. It used to appear
 * only once somebody had registered, so the one person who is allowed to enter the first name had
 * nowhere to enter it and had to wait for a member to register themselves first.
 *
 * <p>An event nobody registers for is not offered either: the server refuses a registration on one,
 * so a form for it would be a form that always fails.
 */
const canRegisterOthers = computed(
    () => !!props.event.requiresRegistration
        && !props.eventGroupPart
        && signsUpOthers.value
        && props.unregisteredMembers.length > 0,
)

/**
 * Whether this entry is one to say yes or no to.
 *
 * <p>Somebody who has said they are not coming is not asking to be let in, so offering to accept or
 * to refuse them asked the station to rule on a question nobody put. Only an entry that wants a
 * place is decided.
 */
function decidable(registration: RegistrationResponse): boolean {
  return !props.eventGroupPart
      && handlesSignUps.value
      && !registration.fromField
      && registration.status !== RegistrationStatus.DECLINED
      && registration.status !== RegistrationStatus.WITHDRAWN
}

/** What to show instead, where a question of the appointment is what puts somebody on the list. */
function heldByFieldNote(registration: RegistrationResponse): string {
  return registration.fieldName
      ? t('eventsUpcoming.heldByNamedField', {field: registration.fieldName})
      : t('eventsUpcoming.heldByField')
}

/** The kinds present among those not on the list yet, so choosing one never empties it by itself. */
const offeredUserTypes = computed(() => userTypesOf(props.unregisteredMembers).toSorted())

const summaries = computed(() => (runsEvent.value ? answerTotals(fields.value, props.registrations) : []))

/** Whether the reader decides the sign-ups, which is what the waiting list's order and moving up are for. */
const decidesSignUps = computed(() => !props.eventGroupPart && handlesSignUps.value)

/**
 * Whether a sign-up waiting for a decision can be put on the waiting list, which only an appointment
 * with a participant limit keeps.
 */
const canQueue = computed(() => decidesSignUps.value && !!props.places)

/** Every sign-up waiting for a decision that can go on the waiting list, in the order they signed up. */
const queueablePending = computed(() => queueableByAge(props.pendingRegistrations))

const manualRegisterMemberId = defineModel<string>('manualRegisterMemberId', {default: ''})

const emit = defineEmits<{
  accept: [registrationId: number]
  deny: [registrationId: number]
  editAnswers: [registrationId: number]
  manualRegister: []
  queue: [registrationIds: number[]]
  reorder: [entry: QueueEntry, position: number]
  moveUp: [entry: QueueEntry]
}>()

/** Picking somebody out of the list puts them on it, which is the only thing this menu is for. */
const {picked, take} = useMemberPick(memberId => {
  manualRegisterMemberId.value = String(memberId)
  emit('manualRegister')
})

/**
 * Whether an answer on this list can be put right here.
 *
 * <p>Whoever runs the appointment collected the answers and is the one reading them, so a wrong one
 * is theirs to correct. An appointment that asks nothing has nothing to correct.
 */
const canEditAnswers = computed(() => runsEvent.value && fields.value.length > 0)

const registrationSummary = computed(() => {
  let accepted = 0, pending = 0, denied = 0, declined = 0, queued = 0
  for (const r of props.registrations) {
    if (r.status === RegistrationStatus.ACCEPTED) accepted++
    else if (r.status === RegistrationStatus.PENDING) pending++
    else if (r.status === RegistrationStatus.DENIED) denied++
    else if (r.status === RegistrationStatus.QUEUED) queued++
    else if (saysNotComing(r, !!props.event.requiresRegistration)) declined++
  }
  return {accepted, pending, denied, declined, queued}
})

function statusLabel(status: string): string {
  if (status === RegistrationStatus.ACCEPTED) return t('eventsUpcoming.statusAccepted')
  if (status === RegistrationStatus.PENDING) return t('eventsUpcoming.statusPending')
  if (status === RegistrationStatus.DENIED) return t('eventsUpcoming.statusDenied')
  if (status === RegistrationStatus.DECLINED) return t('eventsUpcoming.statusDeclined')
  if (status === RegistrationStatus.WITHDRAWN) return t('eventsUpcoming.statusWithdrawn')
  return status
}

</script>

<template>
  <NeutralContainer v-if="registrations.length > 0 || canRegisterOthers || !event.requiresRegistration" class="space-y-4">
    <RegistrationsPanelHeader
        :title="event.requiresRegistration ? t('eventDetail.registrations') : t('eventDetail.attendanceTitle')">
      <slot name="header-actions"/>
    </RegistrationsPanelHeader>

    <template v-if="!event.requiresRegistration">
      <MutedText size="sm" tag="p">{{ t('eventDetail.attendanceHint') }}</MutedText>
      <MutedText v-if="registrations.length === 0" size="sm" tag="p">{{ t('eventDetail.noSignOffs') }}</MutedText>
    </template>

    <WithdrawnAgreementsNotice :registrations="registrations"/>
    <FailureAlert :failure="paymentsFailure"/>

    <div v-if="summaries.length > 0" class="flex flex-wrap gap-x-4 gap-y-1 text-sm">
      <span v-for="summary in summaries" :key="summary.label" class="text-(--text-muted)">
        {{ summary.label }}: <span class="text-(--text) font-medium">{{ summary.text }}</span>
      </span>
    </div>

    <div v-if="registrations.length > 0" class="flex flex-wrap gap-2">
      <SuccessBadge v-if="registrationSummary.accepted > 0">
        {{ registrationSummary.accepted }} {{ t('eventsUpcoming.accepted') }}
      </SuccessBadge>
      <InfoBadge v-if="registrationSummary.pending > 0">
        {{ registrationSummary.pending }} {{ t('eventsUpcoming.pendingCount') }}
      </InfoBadge>
      <ErrorBadge v-if="registrationSummary.denied > 0">
        {{ registrationSummary.denied }} {{ t('eventsRegistrations.denied') }}
      </ErrorBadge>
      <SecondaryBadge v-if="registrationSummary.queued > 0" data-testid="summary-queued">
        {{ t('registrationQueue.waitingCount', {count: registrationSummary.queued}) }}
      </SecondaryBadge>
      <ErrorBadge v-if="registrationSummary.declined > 0">
        {{ registrationSummary.declined }} {{ t('eventsUpcoming.declinedCount') }}
      </ErrorBadge>
    </div>
    <MutedText v-if="places" size="sm" tag="p" data-testid="registrations-places">{{ placesLabel(places, t) }}</MutedText>

    <div v-if="pendingRegistrations.length > 0" class="space-y-2">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <SubHeader>{{ statusLabel('PENDING') }}</SubHeader>
        <SecondaryButton
            v-if="canQueue && queueablePending.length > 1"
            compact
            :icon="['fas', 'list-ol']"
            :disabled="busy"
            data-testid="queue-all-pending"
            @click="emit('queue', queueablePending)"
        >
          {{ t('registrationQueue.putAllOnList') }}
        </SecondaryButton>
      </div>
      <RegistrationStatsTable
          v-if="handlesSignUps"
          :fields="runsEvent ? fields : []"
          :registrations="pendingRegistrations"
          :stats="registrationStats"
          :show-actions="event.requiresConfirmation"
          :can-edit-answers="canEditAnswers"
          :can-queue="canQueue"
          @accept="emit('accept', $event)"
          @deny="emit('deny', $event)"
          @queue="id => emit('queue', [id])"
          @edit-answers="emit('editAnswers', $event)"
      />
      <template v-else>
        <NeutralContainer v-for="reg in pendingRegistrations" :key="reg.id">
          <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
            <div class="flex items-center gap-2">
              <MemberName :identity="reg.memberIdentity ?? null"/>
              <span v-if="reg.createdAt" class="text-xs text-(--text-muted)">{{ formatDateTime(reg.createdAt) }}</span>
            </div>
            <InfoBadge>{{ statusLabel('PENDING') }}</InfoBadge>
          </div>
          <RegistrationFieldAnswers :fields="fields" :values="reg.fields" :overview-only="!runsEvent" class="mt-1"/>
        </NeutralContainer>
      </template>
    </div>

    <QueueSection
        :entries="queue ?? []"
        :can-manage="decidesSignUps"
        :partner-decides="partnerDecides"
        :busy="busy"
        @reorder="(entry, position) => emit('reorder', entry, position)"
        @move-up="entry => emit('moveUp', entry)"
    />

    <div v-for="group in nonPendingRegistrations" :key="group.status" class="space-y-2">
      <ConfirmedRegistrationsTable
          v-if="group.status === RegistrationStatus.ACCEPTED"
          v-model:as-table="confirmedAsTable"
          :title="statusLabel(group.status)"
          :event-id="event.id"
          :effective-date="effectiveDate ?? null"
          :entries="registrations"
          :handles-sign-ups="handlesSignUps" :payments="payments"
          @accept="emit('accept', $event)"
      />
      <SubHeader v-else>{{ statusLabel(group.status) }}</SubHeader>
      <NeutralContainer
          v-for="reg in (group.status === RegistrationStatus.ACCEPTED && confirmedAsTable ? [] : group.entries)"
          :key="reg.id"
      >
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
          <div class="flex items-center gap-2 flex-wrap">
            <MemberName :identity="reg.memberIdentity ?? null"/>
            <span v-if="reg.createdAt" class="text-xs text-(--text-muted)">{{ formatDateTime(reg.createdAt) }}</span>
            <ErrorBadge v-if="reg.answersMissing" :data-testid="`answer-missing-${reg.id}`">
              {{ t('eventDetail.answerMissing') }}
            </ErrorBadge>
            <MutedText v-if="reg.fromField" size="sm" :data-testid="`held-by-field-${reg.id}`">
              {{ heldByFieldNote(reg) }}
            </MutedText>
            <SignUpPaymentBadge v-if="paymentOf(reg)" :state="paymentOf(reg)!" :data-testid="`sign-up-payment-${reg.id}`"/>
          </div>
          <ButtonRow v-if="decidable(reg) || canEditAnswers" pair>
            <template v-if="decidable(reg)">
              <PrimaryButton v-if="reg.status !== RegistrationStatus.ACCEPTED" @click="emit('accept', reg.id)">
                <font-awesome-icon :icon="['fas', 'check']" class="mr-1"/>
                {{ t('eventsRegistrations.accept') }}
              </PrimaryButton>
              <ErrorButton v-if="reg.status !== RegistrationStatus.DENIED" @click="emit('deny', reg.id)">
                <font-awesome-icon :icon="['fas', 'xmark']" class="mr-1"/>
                {{ t('eventsRegistrations.deny') }}
              </ErrorButton>
            </template>
            <EditButton
                v-if="canEditAnswers"
                :data-testid="`edit-answers-${reg.id}`"
                @click="emit('editAnswers', reg.id)"
            />
          </ButtonRow>
        </div>
        <RegistrationFieldAnswers :fields="fields" :values="reg.fields" :overview-only="!runsEvent" class="mt-1"/>
      </NeutralContainer>
    </div>

    <div v-if="canRegisterOthers" data-testid="manual-register" class="space-y-2 pt-2">
      <SubHeader>{{ t('eventDetail.manualRegister') }}</SubHeader>
      <MemberSelectInput
          v-model="picked"
          :members="unregisteredMembers"
          :user-types="offeredUserTypes"
          :placeholder="t('eventDetail.selectMember')"
          @change="take"
      />
    </div>
  </NeutralContainer>
</template>
