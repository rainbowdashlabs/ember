/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {describeFailure, type Failure} from '@/util/failure'
import {RegistrationStatus, StationPermission, type EventRegistrationFieldValue, type PartnerPlacesView, type EventRegistrationField, type RegistrationResponse, type RegistrationStatsResponse, type StationEvent} from '@/api/generated/schema'
import {fromMember, type MemberOption} from '@/components/input/select/memberOption'
import {events, stationMembers as stationMembersApi} from '@/api'
import {useSession} from '@/composables/useSession'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useSignupMemberSet} from '@/composables/useSignupMemberSet'
import {useConfirmAction} from '@/composables/useConfirmAction'
import SignOffConfirm from '@/views/stationview/events/eventshared/eventregistrationactions/SignOffConfirm.vue'
import RegistrationsPanel from './RegistrationsPanel.vue'
import {useRegistrationsInView} from './useRegistrationsInView'
import FederatedRegistrationsPanel from './FederatedRegistrationsPanel.vue'
import AgreementSignersPanel from './AgreementSignersPanel.vue'
import SignupListsMenu from './signuplists/SignupListsMenu.vue'
import RegistrationFieldsModal from '../eventshared/RegistrationFieldsModal.vue'
import EventAnswerDialog from '../eventshared/EventAnswerDialog.vue'
import RegistrationSigningStep from '../eventshared/RegistrationSigningStep.vue'
import {useRegistrationSigningStep} from '@/composables/useRegistrationSigningStep'
import {useHouseholdSignOff} from './useHouseholdSignOff'
import {decidedByStatus, pendingByFairness} from './registrationGroups'
import {isMembersAnswer, isStandingSignUp, maySignUp, membersToRegister, notOpenLabelKey, type AnswerablePerson, type PersonAnswer} from '@/util/eventAnswers'
import {signUpQueues, type Places} from '@/util/eventPlaces'
import {useDatePlaces} from '../eventshared/useDatePlaces'
import RegistrationStatusBadge from '../eventshared/RegistrationStatusBadge.vue'
import QueueDialogs from '../eventshared/QueueDialogs.vue'
import {appointmentStatuses, useQueueActions} from '../eventshared/useQueueActions'
import {appointmentQueueRoutes} from '../eventshared/queueRoutes'
import {useSignUpPayments} from '@/composables/useSignUpPayments'

const props = defineProps<{
  /** Whether the appointment is a part of an event group, whose sign-up goes through the event group. */
  eventGroupPart?: boolean
  event: StationEvent
  eventId: number
  currentMemberId: number
  registrableMembers: AnswerablePerson[]
  hasManagedMembers: boolean
  /** The single date this screen is focused on. Every answer written here belongs to it. */
  effectiveDate: string | null
  /** Everybody the station has today, which is who a list built from these sign-ups can hold. */
  currentMemberIds: number[]
  /** Whether the date in view is already over. */
  datePast?: boolean
  /** How the places of the date stand as the server counts them, partners' members included. */
  datePlaces?: Places | null
}>()

const emit = defineEmits<{
  /** Something done here changed the sign-ups of the date. */
  changed: []
}>()

const {t, locale} = useI18n()
const {canManageEvents, hasPermission} = useSession()

const {loadedRegistrations, loadedFederatedRegs, registrations, federatedRegs} =
    useRegistrationsInView(() => props.event, () => props.effectiveDate)
const {partnerPayments, failure: partnerPaymentsFailure} = useSignUpPayments(() => props.eventId, () => props.effectiveDate, () => federatedRegs.value.length)
const registrationStats = ref<RegistrationStatsResponse[]>([])

/**
 * What each partner may do with this appointment. Read so the list can show which partners decide for
 * themselves rather than offering buttons the server would refuse.
 */
const partnerPlaces = ref<PartnerPlacesView[]>([])
const allMembers = ref<MemberOption[]>([])
const failure = ref<Failure | null>(null)
const manualRegisterMemberId = ref('')

const registrationFields = ref<EventRegistrationField[]>([])
const showFieldsModal = ref(false)
const pendingRegistrationMemberId = ref<number | null>(null)

const pendingRegistrations = computed(() => pendingByFairness(registrations.value, registrationStats.value))

const nonPendingRegistrations = computed(() => decidedByStatus(registrations.value, locale.value))

const unregisteredMembers = computed(() =>
    membersToRegister(allMembers.value, registrations.value))

/** The people holding a place on the date in view, which is what anything built from this tab works from. */
const signupMemberSet = useSignupMemberSet({
  event: () => props.event,
  effectiveDate: () => props.effectiveDate,
  registrations: () => registrations.value,
  federatedRegistrations: () => federatedRegs.value,
  currentMemberIds: () => props.currentMemberIds,
})

function getRegistrationForMember(memberId: number): RegistrationResponse | undefined {
  return registrations.value.find(r => r.memberId === memberId)
}

/**
 * The answer this member currently has standing, which is what their own side of the screen is
 * about. A place given up is one, shown as signed off, and signing up again stays on offer; a refusal
 * taken back is none.
 */
function standingRegistrationFor(memberId: number): RegistrationResponse | undefined {
  const registration = getRegistrationForMember(memberId)
  return registration && isMembersAnswer(registration) ? registration : undefined
}

/**
 * The status the member's own answer is shown as: a place given up reads as signed off, like
 * everywhere else.
 */
function myAnswerStatus(registration: RegistrationResponse): RegistrationStatus {
  return registration.placeGivenUp ? RegistrationStatus.DECLINED : registration.status
}

/**
 * How the places and the waiting list of the date stand, counted from the sign-ups this tab has
 * read. Whoever decides the sign-ups reads partners' members too, so their count follows every
 * action taken here at once.
 */
const datePlaces = useDatePlaces({
  limit: () => props.event.registrationLimit,
  registrations: () => registrations.value,
  partners: () => federatedRegs.value,
  partnerPlaces: () => partnerPlaces.value,
})
const places = datePlaces.places

/** Whether the reader decides the sign-ups and so reads every one of them, partners' members too. */
const decidesSignUps = computed(() => hasPermission(StationPermission.EVENT_REGISTRATION))

/**
 * The places the list shows: the count kept here for whoever decides, and the server's count for
 * everybody else, who cannot read partners' members and would otherwise see fewer than the header.
 */
const shownPlaces = computed(() => decidesSignUps.value ? places.value : (props.datePlaces ?? places.value))

/**
 * The waiting list the list shows, only to whoever decides the sign-ups. Everybody else reads only
 * the station's own part of it, numbered differently from the place their own badge names.
 */
const shownQueue = computed(() => decidesSignUps.value ? datePlaces.queue.value : [])

/** Whether signing up now puts the member on the waiting list rather than giving them a place. */
const joinsQueue = computed(() =>
    signUpQueues(props.datePlaces ?? places.value, !!props.event.requiresConfirmation))

/**
 * Reads the sign-ups. `afterAction` marks this as the catching-up half of something the reader just
 * did, so a failure here is reported as one: the act went through and doing it again would be wrong.
 */
async function loadRegistrations(afterAction = false) {
  try {
    loadedRegistrations.value = await events.listEventRegistrations(props.eventId)
    registrationFields.value = await events.listRegistrationFields(props.eventId).catch(() => [])
    if (hasPermission(StationPermission.EVENT_REGISTRATION) && props.event.requiresRegistration) {
      registrationStats.value = await events.getRegistrationStats(
          props.eventId, props.event.categoryId ?? undefined)
    }
    if (hasPermission(StationPermission.EVENT_REGISTRATION)) {
      loadedFederatedRegs.value = await events.listFederationRegistrations(props.eventId).catch(() => [])
      partnerPlaces.value = await events.getPartnerPlaces(props.eventId).catch(() => [])
      const members = await stationMembersApi.listMembers().catch(() => [])
      allMembers.value = members.map(fromMember)
    }
  } catch (e) {
    const described = describeFailure(e, t)
    failure.value = afterAction ? {...described, message: t('failure.staleAfterAction')} : described
  }
}

async function reloadAndRefresh() {
  await loadRegistrations(true)
  emit('changed')
}

/**
 * Deciding the sign-ups and keeping the waiting list, each followed by reading the tab back.
 *
 * <p>The two are answered for separately. A decision the server took, followed by a refresh that
 * failed, used to show that the decision had been refused, and whoever read that pressed the button again.
 */
const queueActions = useQueueActions(() => places.value, reloadAndRefresh, failure, appointmentQueueRoutes,
    appointmentStatuses(() => registrations.value, () => federatedRegs.value))

const {running: registering, failure: registrationFailure, run: runRegistration} = useAsyncAction(
    async (kind: 'register' | 'decline', memberId: number, fields?: EventRegistrationFieldValue[]) => {
      const request = {
        eventDate: props.effectiveDate ?? undefined,
        memberId: memberId !== props.currentMemberId ? memberId : undefined,
        fields,
      }
      if (kind === 'register') {
        await events.registerForEvent(props.eventId, request)
      } else {
        await events.declineEvent(props.eventId, request)
      }
      await reloadAndRefresh()
    })

const {signingStep, offerSigning, closeSigningStep} = useRegistrationSigningStep()

/**
 * Signs up people of the reader's own household, then offers the documents to bring they still have
 * to sign, as signing up anywhere else does. Whoever is signed up by hand for somebody else is not
 * offered them: they are not the one who signs.
 */
async function registerHousehold(people: {key: number; fields?: EventRegistrationFieldValue[]}[]) {
  for (const person of people) await runRegistration('register', person.key, person.fields)
  if (props.effectiveDate) await offerSigning(props.eventId, props.effectiveDate, people.map(person => person.key))
}

/**
 * Registering asks the event's questions first. Without questions the button stays a button -
 * an event that asks nothing must not gain a dialog.
 */
function registerMember(memberId: number) {
  if (registrationFields.value.length === 0) return registerHousehold([{key: memberId}])
  pendingRegistrationMemberId.value = memberId
  showFieldsModal.value = true
}

async function confirmRegistrationFields(values: EventRegistrationFieldValue[]) {
  const memberId = pendingRegistrationMemberId.value
  if (memberId == null) return
  showFieldsModal.value = false
  pendingRegistrationMemberId.value = null
  if (manualRegisterMemberId.value && Number(manualRegisterMemberId.value) === memberId) {
    await manualRegister(values)
    return
  }
  await registerHousehold([{key: memberId, fields: values}])
}

const {withdrawAll} = useHouseholdSignOff(getRegistrationForMember, reloadAndRefresh)

const showAnswerDialog = ref(false)

/**
 * Everyone this reader answers for. Offered as one dialog only when there is more than one of them: a
 * member answering for themselves is a button, and turning that into a dialog would be a step for nothing.
 */
const household = computed(() => props.registrableMembers)

/**
 * Signs the household up. One of them acts at once, and asks the event's questions on the way if it
 * has any; several open the dialog, where they are ticked and each gets their own questions.
 */
function answerForHousehold() {
  if (household.value.length === 1) {
    return registerMember(household.value[0]!.key)
  }
  showAnswerDialog.value = true
}

/**
 * Everyone in the household who has a place to give up, or a wait on the waiting list to leave while
 * the date is still to come.
 *
 * <p>A place a question of the appointment gives is not one of them: it is not an answer anybody
 * gave, and the way off the list is out of the question that names them.
 */
const withPlace = computed(() =>
    household.value.filter(person => {
      const registration = getRegistrationForMember(person.key)
      return registration !== undefined && isStandingSignUp(registration) && !registration.fromField
          && !(props.datePast && registration.status === RegistrationStatus.QUEUED)
    }))

/** Everyone who may still sign up, which is who the sign-up button is for. */
const withoutPlace = computed(() =>
    household.value.filter(person => maySignUp(getRegistrationForMember(person.key))))

const answerLabel = computed(() => {
  if (joinsQueue.value) return t('registrationQueue.join')
  return withoutPlace.value.length > 1 ? t('events.answerForAll') : t('eventsUpcoming.register')
})

const withdrawLabel = computed(() =>
    withPlace.value.length > 1 ? t('events.declineForAll') : t('eventsUpcoming.unregister'))

/**
 * Signing the household off, which is the press worth asking about most.
 *
 * <p>Every other button that gives up a place gives up one. This one gives up all of them, so a
 * guardian with three children loses three places to a single click and a misplaced finger costs the
 * most here of anywhere. Holding shift carries it out at once, as everywhere else.
 */
const {
  show: showSignOffConfirm,
  request: requestSignOff,
  confirm: confirmSignOff,
} = useConfirmAction<() => Promise<void>>({
  onConfirm: async signOff => signOff(),
  failure,
})

/** Gives up every place the household holds, which is what the one button beside them offers. */
function withdrawHousehold() {
  return withdrawAll(withPlace.value.map(person => person.key))
}

async function confirmHouseholdAnswer(answers: PersonAnswer[]) {
  showAnswerDialog.value = false
  await registerHousehold(answers)
}

const editingRegistration = ref<RegistrationResponse | null>(null)
const showEditAnswers = ref(false)

/**
 * Opens the answers of one registration for correction.
 *
 * <p>Whoever runs the appointment reads these answers to plan from, so a wrong one is theirs to put
 * right rather than something to chase the member about while the list is being counted.
 */
function editAnswers(registrationId: number) {
  const registration = registrations.value.find(entry => entry.id === registrationId)
  if (!registration) return
  editingRegistration.value = registration
  showEditAnswers.value = true
}

const {running: savingAnswers, failure: answersFailure, run: saveAnswers} = useAsyncAction(
    async (values: EventRegistrationFieldValue[]) => {
      const registration = editingRegistration.value
      if (!registration) return
      await events.updateRegistrationFieldValues(registration.id, values)
      showEditAnswers.value = false
      editingRegistration.value = null
      await loadRegistrations()
    })

/**
 * Adding a member by hand asks the same questions. The answers belong to the registration, not to
 * whoever typed them, so a manager fills them in on the member's behalf.
 *
 * <p>On a date whose places are all taken the server asks whether the member goes beyond the limit
 * or onto the waiting list, and the sign-up is sent again with the answer.
 */
async function manualRegister(values?: EventRegistrationFieldValue[]) {
  if (!manualRegisterMemberId.value) return
  if (registrationFields.value.length > 0 && values === undefined) {
    pendingRegistrationMemberId.value = Number(manualRegisterMemberId.value)
    showFieldsModal.value = true
    return
  }
  const memberId = Number(manualRegisterMemberId.value)
  try {
    const sent = await queueActions.sendAsking('signUp', places.value, whenFull =>
        events.registerForEvent(props.eventId, {
          eventDate: props.effectiveDate ?? undefined,
          memberId,
          fields: values,
          whenFull,
        }))
    if (!sent) return
    manualRegisterMemberId.value = ''
    await reloadAndRefresh()
  } catch (e) { failure.value = describeFailure(e, t) }
}

/**
 * The tab loads itself. Its parent only renders it once the event is there, so mounting is the
 * first moment the load can succeed - the parent's own call runs while it is still loading and its
 * ref is therefore still null.
 */
onMounted(loadRegistrations)
</script>

<template>
  <div class="space-y-6">
    <FailureAlert :failure="failure ?? registrationFailure ?? partnerPaymentsFailure"/>

    <NeutralContainer v-if="event.requiresRegistration && !canManageEvents() && !eventGroupPart" class="space-y-3">
      <SubHeader>{{ t('eventDetail.myRegistration') }}</SubHeader>
      <MutedText v-if="registrableMembers.length === 0" class="text-sm" data-testid="registration-not-open">
        {{ t(notOpenLabelKey(hasManagedMembers)) }}
      </MutedText>
      <ButtonRow pair>
        <PrimaryButton v-if="withoutPlace.length > 0" :disabled="registering" data-testid="answer-household"
                       @click="answerForHousehold()">
          <font-awesome-icon :icon="['fas', joinsQueue ? 'list-ol' : 'check']" class="mr-1"/>{{ answerLabel }}
        </PrimaryButton>
        <SecondaryButton v-if="withPlace.length > 0" :disabled="registering" data-testid="withdraw-household"
                         @click="requestSignOff(withdrawHousehold)">
          <font-awesome-icon :icon="['fas', 'rotate-left']" class="mr-1"/>{{ withdrawLabel }}
        </SecondaryButton>
      </ButtonRow>
      <div v-for="member in registrableMembers" :key="member.key" class="flex items-center gap-3 flex-wrap">
        <span v-if="hasManagedMembers" class="text-sm font-medium min-w-24">{{ member.name }}</span>
        <RegistrationStatusBadge
            v-if="standingRegistrationFor(member.key)"
            :status="myAnswerStatus(standingRegistrationFor(member.key)!)"
            :queue-position="standingRegistrationFor(member.key)!.queuePosition"
            :past="datePast"
            :data-testid="`my-answer-${member.key}`"/>
        <SecondaryBadge v-else :data-testid="`my-answer-${member.key}`">{{ t('eventDetail.noAnswerYet') }}</SecondaryBadge>
      </div>
    </NeutralContainer>

    <SignOffConfirm v-model="showSignOffConfirm" :busy="registering" @confirm="confirmSignOff"/>

    <EventAnswerDialog
        v-model="showAnswerDialog"
        :people="household"
        :fields="registrationFields"
        :attending="true"
        :busy="registering"
        :failure="registrationFailure"
        @confirm="confirmHouseholdAnswer"
    />
    <RegistrationSigningStep v-if="signingStep" :model-value="true" :step="signingStep"
                             @update:model-value="shown => { if (!shown) closeSigningStep() }"/>

    <RegistrationsPanel
        v-model:manual-register-member-id="manualRegisterMemberId"
        :event-group-part="eventGroupPart"
        :event="event"
        :registrations="registrations"
        :pending-registrations="pendingRegistrations"
        :non-pending-registrations="nonPendingRegistrations"
        :registration-stats="registrationStats"
        :unregistered-members="unregisteredMembers"
        :registration-fields="registrationFields"
        :effective-date="effectiveDate"
        :places="shownPlaces"
        :queue="shownQueue"
        :partner-decides="datePlaces.partnerDecides"
        :busy="queueActions.busy.value"
        @accept="queueActions.accept"
        @deny="id => queueActions.deny(id)"
        @queue="queueActions.queue"
        @reorder="queueActions.reorder"
        @move-up="queueActions.moveUp"
        @edit-answers="editAnswers"
        @manual-register="manualRegister"
    >
      <template #header-actions>
        <SignupListsMenu
            :event="event"
            :effective-date="effectiveDate"
            :member-set="signupMemberSet"
        />
      </template>
    </RegistrationsPanel>

    <AgreementSignersPanel
        v-if="!event.requiresRegistration && effectiveDate && hasPermission(StationPermission.EVENT_REGISTRATION)"
        :event-id="eventId"
        :date="effectiveDate"
    />

    <RegistrationFieldsModal
        v-model="showEditAnswers"
        :fields="registrationFields"
        :values="editingRegistration?.fields"
        :title="t('eventDetail.editAnswers')"
        :confirm-label="t('common.save')"
        :busy="savingAnswers"
        :failure="answersFailure"
        @confirm="saveAnswers"
    />

    <RegistrationFieldsModal
        v-model="showFieldsModal"
        :fields="registrationFields"
        :busy="registering"
        @confirm="confirmRegistrationFields"
    />

    <FederatedRegistrationsPanel
        v-if="canManageEvents()"
        :event-group-part="eventGroupPart"
        :registrations="federatedRegs" :fields="registrationFields"
        :partner-places="partnerPlaces"
        :queue="datePlaces.queue.value"
        :queue-open="!!places"
        :busy="queueActions.busy.value"
        :payments="partnerPayments"
        @accept="queueActions.acceptPartner"
        @deny="id => queueActions.deny(id, true)"
        @queue="id => queueActions.queuePartners([id])"
    />

    <QueueDialogs :actions="queueActions"/>
  </div>
</template>
