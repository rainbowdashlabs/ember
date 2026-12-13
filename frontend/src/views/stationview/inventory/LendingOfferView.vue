/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import * as federation from '@/api/federation'
import * as lending from '@/api/lending'
import * as termsApi from '@/api/lendingTerms'
import {LendingAudience, StationPermission, type OfferProduct} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useRouteQueryRef} from '@/composables/useRouteQueryRef'
import {useSession} from '@/composables/useSession'
import BulkActions from './lendingofferview/BulkActions.vue'
import OfferCard from './lendingofferview/OfferCard.vue'
import DescriptionDrawer from './lendingofferview/DescriptionDrawer.vue'
import LendingPeriodCard from './lendingofferview/LendingPeriodCard.vue'
import {
  hasTerms, LENDING_AUDIENCES, levelsOf, matchesFilter, noLevels, OFFER_FILTERS, rowsOf,
  type OfferFilter, type OfferLevels, type OfferRow,
} from './lendingofferview/offerRows'

/**
 * The station's offer at all three levels at once (partner stations, its members, the public), with the controls to
 * change it: every product, kind and piece carries a chip per level that shows and sets who it is offered to and, for
 * the members and the public, its terms; its text and photo; several rows at once at a level chosen for them; and the
 * offer as a partner, a member or the public sees it. The filter narrows to what is on offer at any level, at none, or
 * at one. Only the first load shows the spinner: reading the offer again after an edit keeps the cards in place until
 * the new answer arrives, so a dialog opened from a card, such as a set's editor, stays open.
 */
const {t} = useI18n()
const {loaded, hasPermission} = useSession()
const editable = computed(() => hasPermission(StationPermission.INVENTORY_EDIT))
const managesLending = computed(() => hasPermission(StationPermission.INVENTORY_LENDING_MANAGER))

const filterRaw = useRouteQueryRef('filter', 'all')
const filter = computed<OfferFilter>(() => (OFFER_FILTERS as readonly string[]).includes(filterRaw.value) ? filterRaw.value as OfferFilter : 'all')
const viewAs = useRouteQueryRef('viewAs')
const viewAsId = useId()

const products = ref<OfferProduct[]>([])
const levels = ref<OfferLevels>(noLevels())
const partners = ref<{value: string; label: string}[]>([])
const selected = ref(new Set<string>())
const answered = ref(false)

/** The level the page is looked at through: a partner's, or the members' or the public's as a whole. */
const viewedAt = computed<LendingAudience>(() => {
  if (viewAs.value === LendingAudience.MEMBERS || viewAs.value === LendingAudience.PUBLIC) return viewAs.value
  return LendingAudience.PARTNERS
})

/** The partnership the partner offer is read through, where one is chosen. */
const viewedPartner = computed(() => /^\d+$/.test(viewAs.value) ? Number(viewAs.value) : undefined)

/** Reads the offer of every level, the terms of the members and the public, and what the borrower chosen sees. */
async function readOffer() {
  const termLevels = LENDING_AUDIENCES.filter(hasTerms)
  const viewing = viewAs.value !== ''
  const [offers, termLists, viewed] = await Promise.all([
    Promise.all(LENDING_AUDIENCES.map(level => lending.getOffer({audience: level}))),
    Promise.all(termLevels.map(level => termsApi.listTerms(level))),
    viewing
      ? lending.getOffer({audience: viewedAt.value, partnerId: viewedPartner.value, viewAs: viewedAt.value !== LendingAudience.PARTNERS})
      : Promise.resolve(null),
  ])
  return {
    products: viewed ?? offers[0] ?? [],
    levels: levelsOf(
      new Map(LENDING_AUDIENCES.map((level, index) => [level, offers[index] ?? []])),
      new Map(termLevels.map((level, index) => [level, termLists[index] ?? []]))),
  }
}

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  if (!loaded.value) return
  const read = await readOffer()
  if (!isCurrent()) return
  products.value = read.products
  levels.value = read.levels
  answered.value = true
})
const firstLoad = computed(() => loading.value && !answered.value)
watch([loaded, viewAs], () => { void reload() })

/** The partners to offer to and to view the offer as, read once: a change of the offer does not touch them. */
const {failure: partnersFailure, reload: loadPartners} = useAsyncLoader(async (isCurrent) => {
  if (!loaded.value) return
  const partnerList = await federation.listPartners()
  if (!isCurrent()) return
  partners.value = partnerList.map(entry => ({value: String(entry.partner.id), label: entry.partnerStationName}))
})
watch(loaded, () => { void loadPartners() })

const shown = computed(() => products.value.filter(product => matchesFilter(product, filter.value, levels.value)))
const selectedRows = computed<OfferRow[]>(() => shown.value.flatMap(rowsOf).filter(row => selected.value.has(row.key)))
watch(filter, () => { selected.value = new Set() })

function toggle(key: string, value: boolean) {
  const next = new Set(selected.value)
  if (value) next.add(key)
  else next.delete(key)
  selected.value = next
}

async function bulkDone() {
  selected.value = new Set()
  await reload()
}

const editing = ref<OfferRow | null>(null)
const drawerOpen = computed({
  get: () => editing.value !== null,
  set: (value: boolean) => { if (!value) editing.value = null },
})
</script>

<template>
  <ViewContent :title="t('pages.inventory-lending-offer.title')" :subtitle="t('pages.inventory-lending-offer.subtitle')">
    <LendingPeriodCard v-if="managesLending" class="mb-4"/>
    <div class="mb-4 flex flex-wrap items-end justify-between gap-3">
      <div class="flex flex-wrap gap-1" role="group" :aria-label="t('lendingOffer.filterLabel')">
        <SelectionToggleButton v-for="option in OFFER_FILTERS" :key="option" :selected="filter === option"
                               :data-testid="`lending-offer-filter-${option}`" @toggle="filterRaw = option">
          {{ t(`lendingOffer.filter.${option}`) }}
        </SelectionToggleButton>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="viewAsId">{{ t('lendingOffer.viewAs') }}</FieldLabel>
        <SelectInput :id="viewAsId" v-model="viewAs" class="w-full sm:w-64" data-testid="lending-offer-view-as">
          <option value="">{{ t('lendingOffer.viewAsOwn') }}</option>
          <optgroup :label="t('lendingOffer.audience.PARTNERS')">
            <option v-for="option in partners" :key="option.value" :value="option.value">{{ option.label }}</option>
          </optgroup>
          <option :value="LendingAudience.MEMBERS">{{ t('lendingOffer.viewAsLevel.MEMBERS') }}</option>
          <option :value="LendingAudience.PUBLIC">{{ t('lendingOffer.viewAsLevel.PUBLIC') }}</option>
        </SelectInput>
      </div>
    </div>
    <BulkActions v-if="selectedRows.length > 0" :rows="selectedRows" :partners="partners" class="mb-4" @done="bulkDone"/>
    <AsyncSection :failure="failure ?? partnersFailure" :loading="firstLoad" :empty="shown.length === 0" :empty-message="t('lendingOffer.empty')">
      <div class="space-y-3 transition-opacity" :class="{'opacity-60': loading}" :aria-busy="loading">
        <OfferCard v-for="product in shown" :key="product.inventoryId" :product="product" :selected="selected" :editable="editable"
                   :levels="levels" :viewed-at="viewedAt" @toggle="toggle" @edit="editing = $event" @changed="reload()"/>
      </div>
    </AsyncSection>
    <DescriptionDrawer v-if="editing" v-model="drawerOpen" :row="editing" @changed="reload()"/>
  </ViewContent>
</template>
