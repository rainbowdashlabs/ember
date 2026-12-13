/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onBeforeUnmount, ref} from 'vue'
import {useDebounceFn, useEventListener} from '@vueuse/core'
import {useI18n} from 'vue-i18n'
import {formatCents} from '@/util/price'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import StationBadge from '@/components/badge/StationBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {CartDetails, CartLineCheck, CartView} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {servingSource, type CatalogCheckout, type CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import CartDetailsForm from './lendingcartview/CartDetailsForm.vue'
import CartLineRow from './lendingcartview/CartLineRow.vue'
import CheckoutOutcome from './lendingcartview/CheckoutOutcome.vue'
import {checkoutBlock, groupByStation, recount} from './lendingcartview/cartGroups'

/** The list of a catalog: its lines by lending station, what is free of them on its days, and sending it. */
const props = defineProps<{
  /** The catalog the list belongs to, where it is not the one of the page. */
  source?: CatalogSource
}>()

const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const source = useCatalogSource(() => props.source)
const cart = useCatalogCart(source)

const STALE_AFTER_MS = 60_000
const RECHECK_DELAY_MS = 400

const checks = ref<Map<number, CartLineCheck> | null>(null)
const checkedAt = ref(0)
const daysPending = ref(false)
const left = ref(false)
onBeforeUnmount(() => { left.value = true })
const sent = ref<CatalogCheckout | null>(null)

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const loaded = await cart.load()
  if (!isCurrent()) return
  await adoptCatalogDays(loaded)
  void recheck()
})

/**
 * Takes the days chosen in the catalog into a cart that has none yet, so the cart is checked and sent
 * for the days its gear was picked for.
 */
async function adoptCatalogDays(loaded: CartView) {
  const from = typeof route.query.from === 'string' ? route.query.from : ''
  if (loaded.dateFrom || !from) return
  const to = typeof route.query.to === 'string' ? route.query.to : ''
  await cart.setDetails({dateFrom: from, dateTo: to || null, occasion: loaded.occasion, note: loaded.note})
      .catch(() => undefined)
}

const {run: recheck, running: checking, failure: checkFailure} = useAsyncAction(async () => {
  daysPending.value = false
  checks.value = null
  if (cart.lines.value.length === 0) return
  const answer = await source.value.cart.check()
  checks.value = new Map(answer.map(check => [check.lineId, check]))
  checkedAt.value = Date.now()
}, {coalesce: true})
const recheckSoon = useDebounceFn(() => { if (!left.value) void recheck() }, RECHECK_DELAY_MS)

/**
 * Each line's check as it stands now: the free count of the last check against the line's current
 * quantity, so a quantity changed since, or while a check was on its way, needs no partner asked again.
 */
const lineChecks = computed(() => {
  if (!checks.value) return null
  const current = new Map<number, CartLineCheck>()
  for (const line of cart.lines.value) {
    const check = checks.value.get(line.id)
    if (check) current.set(line.id, recount(check, line.quantity))
  }
  return current
})

function recheckWhenStale() {
  if (document.visibilityState !== 'visible' || cart.lines.value.length === 0) return
  if (Date.now() - checkedAt.value > STALE_AFTER_MS) void recheck()
}
useEventListener(document, 'visibilitychange', recheckWhenStale)
useEventListener(window, 'focus', recheckWhenStale)

const {run: change, running: changing, failure: changeFailure} = useAsyncAction(async (step: () => Promise<unknown>) => {
  sent.value = null
  await step()
})

function setQuantity(lineId: number, quantity: number) {
  void change(() => cart.setQuantity(lineId, quantity))
}

function remove(lineId: number) {
  void change(() => cart.remove(lineId))
}

const {run: checkout, running: sending, failure: sendFailure} = useAsyncAction(async () => {
  try {
    sent.value = await source.value.cart.checkout()
    await cart.reload()
  } finally {
    void recheck()
  }
})

const groups = computed(() => groupByStation(cart.lines.value))

/** The source a station's lines belong to, which names their group: a partner station, or the own one. */
function servingOf(stationId: string): CatalogSource {
  return servingSource(source.value.parts ?? [source.value], stationId)
}

/** The non-binding price of the list over its days, where the catalog carries prices and the list has one. */
const estimate = computed(() => {
  const cents = cart.cart.value?.estimateCents
  if (!source.value.showsPrices || cents == null) return ''
  return t('lendingOwn.listEstimate', {price: formatCents(cents)})
})
/** The deposit the list asks, where it asks one. */
const deposit = computed(() => {
  const cents = cart.cart.value?.depositCents
  return cents == null ? '' : t('lendingOwn.listDeposit', {amount: formatCents(cents)})
})
const details = computed(() => ({
  dateFrom: cart.cart.value?.dateFrom ?? '',
  dateTo: cart.cart.value?.dateTo ?? '',
  occasion: cart.cart.value?.occasion ?? '',
  note: cart.cart.value?.note ?? '',
}))
const block = computed(() => checking.value || daysPending.value
  ? 'unchecked'
  : checkoutBlock(cart.lines.value, details.value.dateFrom || null, lineChecks.value))
const blockHint = computed(() => {
  switch (block.value) {
    case 'noDay': return t('lendingCartPage.needsDay')
    case 'notFree': return t('lendingCartPage.needsFree')
    case 'unchecked': return checkFailure.value ? t('lendingCartPage.checkFailed') : t('lendingCartPage.checking')
    default: return ''
  }
})
const busy = computed(() => changing.value || sending.value)

function saveDetails(next: CartDetails) {
  const daysChanged = next.dateFrom !== details.value.dateFrom || (next.dateTo ?? '') !== details.value.dateTo
  void change(async () => {
    await cart.setDetails(next)
    if (!daysChanged) return
    daysPending.value = true
    void recheckSoon()
  })
}

function backToCatalog() {
  void router.push(source.value.routes.catalog(route.query))
}

</script>

<template>
  <ViewContent :title="t(source.labels.cartTitle)" :subtitle="t(source.labels.cartSubtitle)">
    <SecondaryButton :icon="['fas', 'chevron-left']" class="mb-4" @click="backToCatalog">{{ t('lendingProduct.back') }}</SecondaryButton>
    <CheckoutOutcome v-if="sent" :outcome="sent.outcome" :loans="sent.loans" class="mb-4"/>
    <AsyncSection :failure="failure" :loading="loading" :empty="cart.lines.value.length === 0"
                  :empty-message="t(source.labels.list.empty)">
      <div class="space-y-6">
        <section v-for="group in groups" :key="group.stationId" class="space-y-2" data-testid="lending-cart-station">
          <div class="flex flex-wrap items-center gap-2">
            <SubHeader>{{ t(servingOf(group.stationId).labels.list.groupTitle) }}</SubHeader>
            <StationBadge v-if="servingOf(group.stationId).showsStations" :station-name="group.stationName"/>
          </div>
          <ul class="divide-y divide-(--border) rounded-theme border border-(--border)">
            <CartLineRow v-for="line in group.lines" :key="line.id" :line="line" :check="lineChecks?.get(line.id)" :busy="busy"
                         @quantity="quantity => setQuantity(line.id, quantity)"
                         @remove="remove(line.id)"/>
          </ul>
        </section>
        <section class="space-y-2">
          <SubHeader>{{ t('lendingCartPage.forAll') }}</SubHeader>
          <CartDetailsForm :details="details" :longest-days="cart.cart.value?.longestDays" :disabled="busy" @change="saveDetails"/>
        </section>
        <FailureAlert :failure="changeFailure ?? checkFailure ?? sendFailure"/>
        <p v-if="estimate" class="font-medium" data-testid="lending-cart-estimate">{{ estimate }}</p>
        <p v-if="deposit" class="font-medium" data-testid="lending-cart-deposit">{{ deposit }}</p>
        <MutedText v-if="blockHint" tag="p" data-testid="lending-cart-block">{{ blockHint }}</MutedText>
        <ButtonRow align="end">
          <SecondaryButton :icon="['fas', 'rotate']" :disabled="checking || busy" @click="recheck()">
            {{ t('lendingCartPage.recheck') }}
          </SecondaryButton>
          <PrimaryButton :icon="['fas', 'paper-plane']" :disabled="block !== null || busy" data-testid="lending-cart-send"
                         @click="checkout()">
            {{ groups.length === 1 ? t('lendingCartPage.sendOne') : t('lendingCartPage.send', {count: groups.length}) }}
          </PrimaryButton>
        </ButtonRow>
      </div>
    </AsyncSection>
  </ViewContent>
</template>
