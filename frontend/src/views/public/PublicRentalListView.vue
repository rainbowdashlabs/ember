/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DividedList from '@/components/container/DividedList.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {RENTAL_AVAILABILITY_MAX_DAYS, rentalAvailability, rentalTarget} from '@/api/publicRental'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useCatalogCart} from '@/composables/useCatalogCart'
import Alert from '@/components/feedback/Alert.vue'
import {windowTooLong} from '@/components/lending/publicCatalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {titleWithStation} from '@/util/socialMeta'
import CartLineRow from '@/views/stationview/inventory/lendingcartview/CartLineRow.vue'
import ListAvailabilityCalendar from '@/views/stationview/inventory/lendingproductview/ListAvailabilityCalendar.vue'

/**
 * A guest's list of gear to rent from one station: the lines with their numbers, and a calendar of the days on
 * which the whole list is free, from which the guest picks the rental's days.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const source = useCatalogSource()
const cart = useCatalogCart(source)
const {station, stationUid} = usePublicStationAddress()

useHead(computed(() => ({title: titleWithStation(t(source.value.labels.cartTitle), station.value?.name)})))

const {loading, failure} = useAsyncLoader(async () => {
  await cart.load()
})

const fetchAvailability = computed(() => rentalAvailability(stationUid.value))
const lines = computed(() => cart.lines.value.map(line => ({
  target: rentalTarget(line),
  quantity: line.quantity,
  name: line.lineName || line.inventoryName,
})))
const details = computed(() => cart.cart.value)
const tooLong = computed(() => details.value != null && windowTooLong(details.value))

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
    <AsyncSection :loading="loading" :failure="failure" :empty="cart.lines.value.length === 0" :empty-message="t(source.labels.list.empty)">
      <div class="space-y-6">
        <section class="space-y-2">
          <SubHeader>{{ t('publicRental.listLines') }}</SubHeader>
          <DividedList data-testid="public-rental-lines">
            <CartLineRow v-for="line in cart.lines.value" :key="line.id" :line="line" :busy="busy"
                         @quantity="quantity => change(() => cart.setQuantity(line.id, quantity))"
                         @remove="change(() => cart.remove(line.id))"/>
          </DividedList>
        </section>
        <section class="space-y-2">
          <SubHeader>{{ t('publicRental.listDays') }}</SubHeader>
          <MutedText tag="p">{{ t('publicRental.listDaysHint') }}</MutedText>
          <Alert v-if="tooLong" variant="error" data-testid="public-rental-too-long">
            {{ t('publicRental.listTooLong', {days: RENTAL_AVAILABILITY_MAX_DAYS}) }}
          </Alert>
          <ListAvailabilityCalendar :lines="lines" :fetch-availability="fetchAvailability"
                                    :date-from="details?.dateFrom ?? ''" :date-to="details?.dateTo ?? ''" @pick="pick"/>
        </section>
        <FailureAlert :failure="changeFailure"/>
      </div>
    </AsyncSection>
  </ViewContent>
</template>
