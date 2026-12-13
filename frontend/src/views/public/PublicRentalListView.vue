/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DividedList from '@/components/container/DividedList.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {getRentalTerms, RENTAL_AVAILABILITY_MAX_DAYS, rentalAvailability, rentalTarget, sendRentalRequest} from '@/api/publicRental'
import type {PublicTerms} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useCatalogCart} from '@/composables/useCatalogCart'
import Alert from '@/components/feedback/Alert.vue'
import {keepsLists, windowTooLong} from '@/components/lending/publicCatalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {titleWithStation} from '@/util/socialMeta'
import CartLineRow from '@/views/stationview/inventory/lendingcartview/CartLineRow.vue'
import ListAvailabilityCalendar from '@/views/stationview/inventory/lendingproductview/ListAvailabilityCalendar.vue'
import RentalRequestForm from './publicrentallistview/RentalRequestForm.vue'
import RentalRequestSent from './publicrentallistview/RentalRequestSent.vue'
import {rentalAskOf, type GuestDetails} from './publicrentallistview/rentalRequest'
import {useRentalEstimate} from './publicrentallistview/useRentalEstimate'
import {formatCents} from '@/util/price'

/**
 * A guest's list of gear to rent from one station: the lines with their numbers, a calendar of the days on which the
 * whole list is free, from which the guest picks the rental's days, and the request the guest sends. Once the
 * station took the request, the list is emptied and the page shows that a mail with a link to confirm it is on its
 * way.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const source = useCatalogSource()
const cart = useCatalogCart(source)
const {station, stationUid} = usePublicStationAddress()

useHead(computed(() => ({title: titleWithStation(t(source.value.labels.cartTitle), station.value?.name)})))

const terms = ref<PublicTerms | null>(null)
const sentTo = ref('')

const {loading, failure} = useAsyncLoader(async () => {
  await cart.load()
})

const {loading: termsLoading, failure: termsFailure} = useAsyncLoader(async (isCurrent) => {
  const read = await getRentalTerms(stationUid.value)
  if (isCurrent()) terms.value = read
})

const fetchAvailability = computed(() => rentalAvailability(stationUid.value))
const lines = computed(() => cart.lines.value.map(line => ({
  target: rentalTarget(line),
  quantity: line.quantity,
  name: line.lineName || line.inventoryName,
})))
const details = computed(() => cart.cart.value)
const keptInBrowser = ref(true)
onMounted(() => { keptInBrowser.value = keepsLists() })
const longestDays = computed(() => Math.min(RENTAL_AVAILABILITY_MAX_DAYS, terms.value?.longestDays ?? RENTAL_AVAILABILITY_MAX_DAYS))
const tooLong = computed(() => details.value != null && windowTooLong(details.value, longestDays.value))
const listReady = computed(() => cart.lines.value.length > 0 && !!details.value?.dateFrom && !tooLong.value)

const {estimate, failure: estimateFailure, priced} = useRentalEstimate(stationUid, details, listReady, t)
const pricedLines = computed(() => priced(cart.lines.value))
const total = computed(() => estimate.value?.estimateCents == null ? '' : t('publicRental.estimate', {price: formatCents(estimate.value.estimateCents)}))
const deposit = computed(() => estimate.value?.depositCents == null ? '' : t('publicRental.deposit', {amount: formatCents(estimate.value.depositCents)}))

const {run: send, running: sending, failure: sendFailure} = useAsyncAction(async (guest: GuestDetails) => {
  const list = cart.cart.value
  if (!list) return
  await sendRentalRequest(stationUid.value, rentalAskOf(guest, list))
  for (const line of list.lines) await cart.remove(line.id)
  await cart.setDetails({dateFrom: null, dateTo: null, occasion: '', note: ''})
  sentTo.value = guest.mail ?? ''
})

const {run: change, running: busy, failure: changeFailure} = useAsyncAction(async (step: () => Promise<unknown>) => {
  await step()
})

function pick(from: string, to: string) {
  const current = details.value
  void change(() => cart.setDetails({dateFrom: from, dateTo: to || null, occasion: current?.occasion ?? '', note: current?.note ?? ''}))
}

function backToCatalog() {
  void router.push(source.value.routes.catalog(route.query))
}
</script>

<template>
  <ViewContent :title="t(source.labels.cartTitle)" :subtitle="t(source.labels.cartSubtitle)">
    <SecondaryButton :icon="['fas', 'chevron-left']" class="mb-4" @click="backToCatalog">{{ t('lendingProduct.back') }}</SecondaryButton>
    <RentalRequestSent v-if="sentTo" :mail="sentTo"/>
    <AsyncSection v-else :loading="loading" :failure="failure" :empty="cart.lines.value.length === 0" :empty-message="t(source.labels.list.empty)">
      <div class="space-y-6">
        <MutedText v-if="!keptInBrowser" tag="p" data-testid="public-rental-not-kept">{{ t('publicRental.notKept') }}</MutedText>
        <section class="space-y-2">
          <SubHeader>{{ t('publicRental.listLines') }}</SubHeader>
          <DividedList data-testid="public-rental-lines">
            <CartLineRow v-for="line in pricedLines" :key="line.id" :line="line" :busy="busy"
                         @quantity="quantity => change(() => cart.setQuantity(line.id, quantity))"
                         @remove="change(() => cart.remove(line.id))"/>
          </DividedList>
        </section>
        <section class="space-y-2">
          <SubHeader>{{ t('publicRental.listDays') }}</SubHeader>
          <MutedText tag="p">{{ t('publicRental.listDaysHint') }}</MutedText>
          <Alert v-if="tooLong" variant="error" data-testid="public-rental-too-long">
            {{ t('publicRental.listTooLong', {days: longestDays}) }}
          </Alert>
          <ListAvailabilityCalendar :lines="lines" :fetch-availability="fetchAvailability"
                                    :date-from="details?.dateFrom ?? ''" :date-to="details?.dateTo ?? ''" @pick="pick"/>
        </section>
        <p v-if="total" class="font-medium" data-testid="public-rental-estimate">{{ total }}</p>
        <p v-if="deposit" class="font-medium" data-testid="public-rental-deposit">{{ deposit }}</p>
        <FailureAlert :failure="changeFailure ?? estimateFailure"/>
        <AsyncSection :loading="termsLoading && !terms" :failure="termsFailure">
          <RentalRequestForm v-if="terms" :terms="terms" :list-ready="listReady" :sending="sending" @send="send"/>
        </AsyncSection>
        <FailureAlert :failure="sendFailure"/>
      </div>
    </AsyncSection>
  </ViewContent>
</template>
