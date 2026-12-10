/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Alert from '@/components/feedback/Alert.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import PartnerOffers from './lendingcollectview/PartnerOffers.vue'
import CollectedList, {type CollectedEntry} from './lendingcollectview/CollectedList.vue'
import {equipment, events as eventsApi, lending} from '@/api'
import type {KindOffer, LineCheck, NeedCoverage, Reservation, ReservationAsk, SetOffer} from '@/api/generated/schema'
import {ownStockForAppointment} from '@/components/lending/catalogSource'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import {offerReservation, setReservation, unreserved} from './lendingcollectview/ownReservations'
import {canPickSet, entryKey, setsMessage, withPicked, withSet, type PickedSet} from './lendingcollectview/collectSets'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {describeFailure, type Failure} from '@/util/failure'
import {reportCaughtError} from '@/util/devErrorReporter'

const {t} = useI18n()
const route = useRoute()

const eventId = computed(() => (route.query.eventId ? Number(route.query.eventId) : null))
const date = computed(() => (typeof route.query.date === 'string' ? route.query.date : null))

const offers = ref<KindOffer[]>([])
const setOffers = ref<SetOffer[]>([])
const picked = ref<PickedSet[]>([])
const messagesMissing = ref('')
const emptyReason = ref<string | null>(null)
const lines = ref<NeedCoverage[]>([])
/** The lines still lacking something, which the partners' offers are matched against. */
const open = computed(() => lines.value.filter(line => line.missing > 0))
/** The lines own gear can still be reserved for: anything of them nothing firm answers yet. */
const reservable = computed(() => lines.value.filter(line => unreserved(line) > 0))
const entries = ref<CollectedEntry[]>([])
const checks = ref<LineCheck[]>([])
const sent = ref('')
const occasion = ref('')
const ownOffers = ref<KindOffer[]>([])
const ownSets = ref<SetOffer[]>([])
const reserved = ref<Reservation[]>([])
/** The line an own offer is reserved for, a substitute's included; empty to take the line asking for its gear. */
const forLine = ref('')
const forLineId = useId()
const chosenLine = computed(() => reservable.value.find(line => String(line.need.id) === forLine.value) ?? null)

/** The station's own gear for the appointment's date, which is reserved at once rather than asked for. */
const ownSource = computed(() => (eventId.value && date.value ? ownStockForAppointment(eventId.value, date.value) : null))

const OWN_TEXTS = {
  title: 'lendingCollect.ownTitle',
  setsTitle: 'lendingCollect.ownSetsTitle',
  nothingFree: 'lendingCollect.ownNothingFree',
}

/**
 * The appointment the gear is being gathered for, at the head of the page. Collecting for two of
 * them is two tabs that would otherwise read the same word. The plain wording stands while the
 * appointment loads and where the page was opened without one.
 */
const pageTitle = computed(() => (occasion.value
    ? t('pages.inventory-lending-collect.titleNamed', {name: occasion.value})
    : t('pages.inventory-lending-collect.title')))

const {loading, failure, reload} = useAsyncLoader(async () => {
  const answer = await lending.listKindOffers(date.value ? {from: date.value, to: date.value} : undefined)
  offers.value = answer.offers
  setOffers.value = answer.sets
  emptyReason.value = answer.emptyReason
  if (eventId.value && date.value) {
    await loadOccasion(eventId.value, date.value)
    await loadOwn()
  }
})

/** The own gear free on the appointment's date and what is already set aside for it. */
async function loadOwn() {
  const source = ownSource.value
  if (!source?.listKindOffers || !eventId.value || !date.value) return
  const answer = await source.listKindOffers()
  ownOffers.value = answer.offers
  ownSets.value = answer.sets
  reserved.value = await equipment.reservations(eventId.value, date.value)
}

/**
 * The appointment the equipment is collected for and what it still lacks.
 *
 * <p>Only the heading and the matching depend on it, so an appointment the reader may not see, or
 * one that is gone, leaves them with the plain list of offers rather than no list at all.
 */
async function loadOccasion(id: number, day: string) {
  try {
    lines.value = await equipment.coverage(id, day)
    occasion.value = (await eventsApi.getEvent(id)).name ?? ''
  } catch (e) {
    lines.value = []
    occasion.value = ''
    reportCaughtError(e, 'lending appointment')
  }
}

onMounted(reload)

/** The line of an appointment's needs a picked offer would fill, matched by what it is called. */
function needFor(label: string): number | null {
  const match = open.value.find(line => line.label === label)
  return match ? match.need.id : null
}

/** Counts again what the picked lines are still worth, which nothing has been holding meanwhile. */
async function refreshChecks() {
  if (!date.value || entries.value.length === 0) {
    checks.value = []
    return
  }
  const answer = await equipment.checkCollected(
      date.value,
      date.value,
      entries.value.map(entry => ({
        owningStationId: entry.owningStationId,
        inventoryId: entry.inventoryId,
        artId: entry.artId,
        itemId: entry.itemId,
        quantity: entry.quantity,
        needId: entry.needId,
      })))
  checks.value = answer.lines
}

const {failure: recheckFailure, run: recheck} = useAsyncAction(refreshChecks)

const sending = ref(false)
const sendFailure = ref<Failure | null>(null)

/**
 * Sends the list, one request per station. Availability is counted again first and what has moved is
 * shown, because nothing was held while the list was assembled.
 *
 * <p>One request per station means a failure halfway leaves the stations before it already asked. The
 * server answering the fourth request knows nothing of the three that went through, so the count is
 * kept here and shown: a reader who presses send again otherwise asks three stations twice for
 * the same gear, and somebody at each of them has to work out which of the two to refuse.
 */
async function send() {
  if (!date.value) return
  sending.value = true
  sendFailure.value = null
  sent.value = ''
  messagesMissing.value = ''
  const unsent: string[] = []

  const stations = [...new Set(entries.value.map(entry => entry.owningStationId))]
  let reached = 0
  try {
    await refreshChecks()
    for (const stationId of stations) {
      const request = await lending.createRequest({
        owningStationId: stationId,
        dateFrom: date.value,
        dateTo: date.value,
        eventId: eventId.value,
        eventDate: date.value,
        items: entries.value
            .filter(entry => entry.owningStationId === stationId)
            .map(entry => ({
              inventoryId: entry.inventoryId,
              itemId: entry.itemId,
              artId: entry.artId,
              quantity: entry.quantity,
              needId: entry.needId,
            })),
      })
      reached++
      const message = setsMessage(picked.value, stationId)
      if (message) {
        try {
          await lending.sendMessage(request.request.id, message)
        } catch (e) {
          reportCaughtError(e, 'lending first message')
          unsent.push(entries.value.find(entry => entry.owningStationId === stationId)?.stationName ?? '')
        }
      }
    }
  } catch (e) {
    const described = describeFailure(e, t)
    sendFailure.value = reached > 0
        ? {...described, message: t('lendingCollect.sentPartly', {count: reached})}
        : described
    return
  } finally {
    sending.value = false
    if (unsent.length > 0) messagesMissing.value = t('lendingCollect.messagesMissing', {stations: unsent.join(', ')})
  }

  sent.value = t('lendingCollect.sentCount', {count: stations.length})
  entries.value = []
  checks.value = []
  picked.value = []
}

/**
 * Sets own gear aside at once, which takes it out of what is free for anybody else: one offer or a whole set
 * in one request, all of it or nothing. Afterwards the own offers, the reservations and what the appointment
 * still lacks are read again.
 */
const {failure: reserveFailure, run: reserveAll} = useAsyncAction(async (parts: ReservationAsk[]) => {
  if (!eventId.value || !date.value) return
  await equipment.reserve(eventId.value, date.value, parts)
  await loadOccasion(eventId.value, date.value)
  await loadOwn()
})

/** Reserves as many of an own offer as its line still lacks, for the line chosen or the one asking for it. */
function reserveOffer(offer: KindOffer) {
  return reserveAll([offerReservation(offer, chosenLine.value, reservable.value)])
}

/** Reserves one whole own set, all its parts or none. */
function reserveSet(set: SetOffer) {
  return reserveAll(setReservation(set, reservable.value))
}

const {failure: releaseFailure, run: release} = useAsyncAction(async (reservationId: number) => {
  if (!eventId.value || !date.value) return
  await equipment.releaseReservation(eventId.value, reservationId)
  await loadOccasion(eventId.value, date.value)
  await loadOwn()
})

const actionFailure = computed(() => sendFailure.value ?? recheckFailure.value ?? reserveFailure.value ?? releaseFailure.value)

async function pick(offer: KindOffer) {
  const key = entryKey(offer.stationId, offer.inventoryId, offer.artId, null)
  if (entries.value.some(entry => entry.key === key)) return
  entries.value.push({
    key,
    owningStationId: offer.stationId,
    stationName: offer.stationName,
    inventoryId: offer.inventoryId,
    inventoryName: offer.inventoryName,
    artId: offer.artId,
    itemId: null,
    label: offer.artName ?? offer.inventoryName,
    quantity: 1,
    needId: needFor(offer.artName ?? offer.inventoryName),
  })
  await recheck()
}

/** Picks a set as its parts, and keeps its name for the first message of the request to its station. */
async function pickSet(set: SetOffer) {
  if (!canPickSet(entries.value, picked.value, set)) return
  entries.value = withSet(entries.value, set, needFor)
  picked.value = withPicked(picked.value, set)
  await recheck()
}

function remove(key: string) {
  entries.value = entries.value.filter(entry => entry.key !== key)
  const stations = new Set(entries.value.map(entry => entry.owningStationId))
  picked.value = picked.value.filter(set => stations.has(set.stationId))
  recheck()
}

</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.inventory-lending-collect.subtitle')">
    <Spinner v-if="loading" size="lg"/>
    <FailureAlert :failure="failure"/>
    <FailureAlert :failure="actionFailure" data-testid="collected-error"/>
    <Alert v-if="!date" variant="info" data-testid="collect-no-date">{{ t('lendingCollect.noDate') }}</Alert>
    <Alert v-if="sent" variant="success" data-testid="collected-sent">{{ sent }}</Alert>
    <Alert v-if="messagesMissing" variant="info" data-testid="collected-messages-missing">{{ messagesMissing }}</Alert>

    <NeutralContainer v-if="occasion" class="mb-4" data-testid="collect-occasion">
      {{ t('lendingCollect.forOccasion', {occasion, date: date ?? ''}) }}
    </NeutralContainer>

    <div class="grid gap-6 md:grid-cols-2">
      <NeutralContainer v-if="ownSource" class="md:col-span-2 space-y-3" data-testid="own-offers">
        <div v-if="reservable.length > 0" class="space-y-1">
          <FieldLabel :for="forLineId">{{ t('lendingCollect.forLine') }}</FieldLabel>
          <SelectInput :id="forLineId" v-model="forLine" class="w-full sm:w-72" data-testid="own-for-line">
            <option value="">{{ t('lendingCollect.forLineMatching') }}</option>
            <option v-for="line in reservable" :key="line.need.id" :value="String(line.need.id)">{{ line.label }}</option>
          </SelectInput>
        </div>
        <PartnerOffers
            :offers="ownOffers"
            :sets="ownSets"
            :can-pick="() => true"
            :empty-reason="null"
            :source="ownSource"
            :texts="OWN_TEXTS"
            testid="own-stock-offers"
            @pick="reserveOffer"
            @pick-set="reserveSet"
        />
      </NeutralContainer>
      <NeutralContainer>
        <PartnerOffers :offers="offers" :sets="setOffers" :can-pick="set => canPickSet(entries, picked, set)" :empty-reason="emptyReason" @pick="pick" @pick-set="pickSet"/>
      </NeutralContainer>
      <NeutralContainer>
        <CollectedList
            :entries="entries"
            :checks="checks"
            :sending="sending"
            :can-send="!!date"
            :reservations="reserved"
            @remove="remove"
            @send="send"
            @release="release"
        />
      </NeutralContainer>
    </div>
  </ViewContent>
</template>
