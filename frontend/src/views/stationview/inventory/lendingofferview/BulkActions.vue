/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, useId} from 'vue'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MultiSelectInput from '@/components/input/select/MultiSelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import * as lending from '@/api/lending'
import {useAsyncAction} from '@/composables/useAsyncAction'
import * as termsApi from '@/api/lendingTerms'
import {LendingAudience, type ShareChange} from '@/api/generated/schema'
import TermsFields from './TermsFields.vue'
import {hasTerms, LENDING_AUDIENCES, type OfferRow} from './offerRows'
import {anyPrice, draftOf, pricesOf} from './termsDraft'

/**
 * What can be done with every selected row at once at one level, chosen first, sent as one call: offer to everybody at the
 * level, offer to chosen partners, withdraw, or for the members and the public give them one price. Withdrawing a
 * product removes its rule, and the server takes back what its kinds and pieces grant with it; single pieces of an
 * inventory of copies keep their rules, which live on the inventory's page. Withdrawing a kind or a piece holds it
 * back. A price set this way leaves each row's note and maximum as they are.
 */
const props = defineProps<{
  rows: OfferRow[]
  partners: {value: string; label: string}[]
}>()

/** The level the rules and prices are set at. */
const audience = ref<LendingAudience>(LendingAudience.PARTNERS)

const emit = defineEmits<{
  done: []
}>()

const {t} = useI18n()
const pickerOpen = ref(false)
const chosen = ref<string[]>([])
const pickerId = useId()
const priceOpen = ref(false)
const priceDraft = ref(draftOf(undefined))

const {run, running, failure} = useAsyncAction(async (change: (row: OfferRow) => ShareChange) => {
  await lending.setSharesInBulk(props.rows.map(change), audience.value)
  pickerOpen.value = false
  emit('done')
})

function levelOf(row: OfferRow) {
  return lending.SHARE_LEVEL_OF[row.target]
}

function offerToAll() {
  void run(row => ({level: levelOf(row), id: row.id, grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}))
}

function offerToChosen() {
  const partnerIds = chosen.value.map(Number)
  void run(row => ({level: levelOf(row), id: row.id, grant: 'GRANT', scope: 'SPECIFIC', partnerIds}))
}

const {run: setPrice, running: pricing, failure: priceFailure} = useAsyncAction(async () => {
  const prices = pricesOf(priceDraft.value)
  await termsApi.setTermsInBulk(audience.value, props.rows.map(row => ({level: levelOf(row), id: row.id, ...prices, remove: false})))
  priceOpen.value = false
  emit('done')
})

function openPrice() {
  priceDraft.value = draftOf(undefined)
  priceOpen.value = true
}

function withdraw() {
  void run(row => row.target === 'inventory'
    ? {level: levelOf(row), id: row.id, grant: null}
    : {level: levelOf(row), id: row.id, grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: []})
}
</script>

<template>
  <div class="space-y-2 rounded-theme border border-(--border) p-3" data-testid="lending-offer-bulk">
    <MutedText tag="p">{{ rows.length === 1 ? t('lendingOffer.selectedOne') : t('lendingOffer.selected', {count: rows.length}) }}</MutedText>
    <div class="flex flex-wrap gap-1" role="group" :aria-label="t('lendingOffer.bulkLevel')">
      <SelectionToggleButton v-for="option in LENDING_AUDIENCES" :key="option" :selected="audience === option"
                             :data-testid="`lending-offer-bulk-level-${option}`" @toggle="audience = option">
        {{ t(`lendingOffer.audience.${option}`) }}
      </SelectionToggleButton>
    </div>
    <ButtonRow>
      <PrimaryButton :icon="['fas', 'share-nodes']" :disabled="running" @click="offerToAll">{{ t(`lendingOffer.bulkAll.${audience}`) }}</PrimaryButton>
      <SecondaryButton v-if="audience === LendingAudience.PARTNERS" :icon="['fas', 'users']" :disabled="running"
                       @click="chosen = []; pickerOpen = true">
        {{ t('lendingOffer.bulkSome') }}
      </SecondaryButton>
      <SecondaryButton v-if="hasTerms(audience)" :icon="['fas', 'tag']" :disabled="pricing" data-testid="lending-offer-bulk-price"
                       @click="openPrice">
        {{ t('lendingOffer.bulkPrice') }}
      </SecondaryButton>
      <ErrorButton :icon="['fas', 'ban']" :disabled="running" data-confirm-always @click="withdraw">{{ t('lendingOffer.bulkWithdraw') }}</ErrorButton>
    </ButtonRow>
    <FailureAlert :failure="failure ?? priceFailure"/>
    <Modal v-model="priceOpen" data-confirm-always>
      <div class="space-y-3">
        <SectionHeader>{{ t('lendingOffer.bulkPrice') }}</SectionHeader>
        <TermsFields v-model="priceDraft" only-price :disabled="pricing"/>
        <MutedText tag="p">{{ t('lendingOffer.bulkPriceHint') }}</MutedText>
        <ButtonRow pair align="end">
          <SecondaryButton @click="priceOpen = false">{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton :disabled="pricing || !anyPrice(priceDraft)" data-testid="lending-offer-bulk-price-apply"
                         @click="setPrice()">
            {{ t('lendingOffer.bulkApply') }}
          </PrimaryButton>
        </ButtonRow>
      </div>
    </Modal>
    <Modal v-model="pickerOpen" data-confirm-always>
      <div class="space-y-3">
        <SectionHeader>{{ t('lendingOffer.bulkSome') }}</SectionHeader>
        <FieldLabel :for="pickerId">{{ t('lendingOffer.partners') }}</FieldLabel>
        <MultiSelectInput :id="pickerId" v-model="chosen" :options="partners"/>
        <ButtonRow pair align="end">
          <SecondaryButton @click="pickerOpen = false">{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton :disabled="running || chosen.length === 0" @click="offerToChosen">{{ t('lendingOffer.bulkApply') }}</PrimaryButton>
        </ButtonRow>
      </div>
    </Modal>
  </div>
</template>
