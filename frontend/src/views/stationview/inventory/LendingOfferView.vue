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
import MutedText from '@/components/typography/MutedText.vue'
import * as federation from '@/api/federation'
import * as lending from '@/api/lending'
import * as termsApi from '@/api/lendingTerms'
import {LendingAudience, StationPermission, type LendingTerms, type OfferProduct} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useRouteQueryRef} from '@/composables/useRouteQueryRef'
import {useSession} from '@/composables/useSession'
import BulkActions from './lendingofferview/BulkActions.vue'
import OfferCard from './lendingofferview/OfferCard.vue'
import DescriptionDrawer from './lendingofferview/DescriptionDrawer.vue'
import LendingPeriodCard from './lendingofferview/LendingPeriodCard.vue'
import {
  choicesByRow, hasTerms, LENDING_AUDIENCES, matchesFilter, OFFER_FILTERS, otherTermsAudience, rowsOf, termsByRow,
  type LevelMarks, type OfferFilter, type OfferLevel, type OfferRow,
} from './lendingofferview/offerRows'

/**
 * The station's offer at one of its three levels (partner stations, its members, the public), with the controls
 * to change it: who each product, kind and piece is offered to, its text and photo, for the members and the public
 * its terms, several rows at once, and the offer as a partner, a member or the public sees it. Each row also shows
 * how it is offered at the other two levels. Only the first load shows the spinner: reading the offer again after
 * an edit keeps the cards in place until the new answer arrives, so a dialog opened from a card, such as a set's
 * editor, stays open.
 */
const {t} = useI18n()
const {loaded, hasPermission} = useSession()
const editable = computed(() => hasPermission(StationPermission.INVENTORY_EDIT))
const managesLending = computed(() => hasPermission(StationPermission.INVENTORY_LENDING_MANAGER))

const filterRaw = useRouteQueryRef('filter', 'all')
const filter = computed<OfferFilter>(() => (OFFER_FILTERS as readonly string[]).includes(filterRaw.value) ? filterRaw.value as OfferFilter : 'all')
const audienceRaw = useRouteQueryRef('audience', LendingAudience.PARTNERS)
const audience = computed<LendingAudience>(() => LENDING_AUDIENCES.find(level => level === audienceRaw.value) ?? LendingAudience.PARTNERS)
const viewAs = useRouteQueryRef('viewAs')
const viewAsId = useId()

const products = ref<OfferProduct[]>([])
const others = ref<{audience: LendingAudience; marks: LevelMarks}[]>([])
const terms = ref<ReadonlyMap<LendingAudience, readonly LendingTerms[]>>(new Map())
const partners = ref<{value: string; label: string}[]>([])
const selected = ref(new Set<string>())
const answered = ref(false)

/** The partnership the partner offer is read through, where one is chosen. */
function partnerIdOf(level: LendingAudience): number | undefined {
  return level === LendingAudience.PARTNERS && /^\d+$/.test(viewAs.value) ? Number(viewAs.value) : undefined
}

/** Reads the offer of the level, as the borrower chosen sees it where one is, with the terms it shows. */
async function readOffer() {
  const level = audience.value
  const termLevels = hasTerms(level) ? [level, otherTermsAudience(level)] : []
  const [offered, termLists] = await Promise.all([
    lending.getOffer({audience: level, partnerId: partnerIdOf(level), viewAs: level !== LendingAudience.PARTNERS && viewAs.value === 'true'}),
    Promise.all(termLevels.map(other => termsApi.listTerms(other))),
  ])
  return {offered, terms: new Map(termLevels.map((other, index) => [other, termLists[index] ?? []]))}
}

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  if (!loaded.value) return
  const read = await readOffer()
  if (!isCurrent()) return
  products.value = read.offered
  terms.value = read.terms
  answered.value = true
})
const firstLoad = computed(() => loading.value && !answered.value)
watch([loaded, viewAs, audience], () => { void reload() })
watch(audience, () => {
  viewAs.value = ''
  selected.value = new Set()
  others.value = []
})

/**
 * How the other two levels offer each row, read on the first load and on a switch of level only: a change on this
 * page touches the level edited and leaves theirs as it was.
 */
const {failure: othersFailure, reload: loadOthers} = useAsyncLoader(async (isCurrent) => {
  if (!loaded.value) return
  const otherLevels = LENDING_AUDIENCES.filter(other => other !== audience.value)
  const offers = await Promise.all(otherLevels.map(other => lending.getOffer({audience: other})))
  if (!isCurrent()) return
  others.value = otherLevels.map((other, index) => ({audience: other, marks: choicesByRow(offers[index] ?? [])}))
})
watch([loaded, audience], () => { void loadOthers() })

const level = computed<OfferLevel>(() => {
  const other = hasTerms(audience.value) ? otherTermsAudience(audience.value) : null
  return {
    audience: audience.value,
    others: others.value,
    terms: termsByRow(terms.value.get(audience.value) ?? []),
    otherTerms: other ? {audience: other, terms: termsByRow(terms.value.get(other) ?? [])} : null,
  }
})

/** The partners to offer to and to view the offer as, read once: a change of the offer does not touch them. */
const {failure: partnersFailure, reload: loadPartners} = useAsyncLoader(async (isCurrent) => {
  if (!loaded.value) return
  const partnerList = await federation.listPartners()
  if (!isCurrent()) return
  partners.value = partnerList.map(entry => ({value: String(entry.partner.id), label: entry.partnerStationName}))
})
watch(loaded, () => { void loadPartners() })

/** Who the offer can be viewed as at the level: each partner station, or a member or the public as a whole. */
const viewAsOptions = computed(() => audience.value === LendingAudience.PARTNERS
  ? partners.value
  : [{value: 'true', label: t(`lendingOffer.viewAsLevel.${audience.value}`)}])

const shown = computed(() => products.value.filter(product => matchesFilter(product, filter.value)))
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
    <div class="mb-3 space-y-1">
      <div class="flex flex-wrap gap-1" role="group" :aria-label="t('lendingOffer.audienceLabel')">
        <SelectionToggleButton v-for="option in LENDING_AUDIENCES" :key="option" :selected="audience === option"
                               :data-testid="`lending-offer-audience-${option}`" @toggle="audienceRaw = option">
          {{ t(`lendingOffer.audience.${option}`) }}
        </SelectionToggleButton>
      </div>
      <MutedText tag="p" data-testid="lending-offer-audience-hint">{{ t(`lendingOffer.audienceHint.${audience}`) }}</MutedText>
    </div>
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
          <option v-for="option in viewAsOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
        </SelectInput>
      </div>
    </div>
    <BulkActions v-if="selectedRows.length > 0" :rows="selectedRows" :partners="partners" :audience="audience" class="mb-4"
                 @done="bulkDone"/>
    <AsyncSection :failure="failure ?? othersFailure ?? partnersFailure" :loading="firstLoad" :empty="shown.length === 0" :empty-message="t('lendingOffer.empty')">
      <div class="space-y-3 transition-opacity" :class="{'opacity-60': loading}" :aria-busy="loading">
        <OfferCard v-for="product in shown" :key="product.inventoryId" :product="product" :selected="selected" :editable="editable"
                   :level="level" @toggle="toggle" @edit="editing = $event" @changed="reload()"/>
      </div>
    </AsyncSection>
    <DescriptionDrawer v-if="editing" v-model="drawerOpen" :row="editing" @changed="reload()"/>
  </ViewContent>
</template>
