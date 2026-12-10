/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as rental from '@/api/lendingRental'
import type {InvoicingView} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Where the invoices of loans are booked: a fund the reader keeps the books of and an income category. The holder of
 * the fund issues the invoices and decides whether they carry VAT. Someone who manages lending without keeping those
 * books sees the setting and may stop the invoices, but cannot point them elsewhere.
 */
const {t} = useI18n()
const ids = {fund: useId(), category: useId()}

const view = ref<InvoicingView | null>(null)
const fundId = ref<number | null>(null)
const categoryId = ref<number | null>(null)
const actionFailure = ref<Failure | null>(null)

function adopt(read: InvoicingView) {
  view.value = read
  fundId.value = read.setting?.keptByYou ? read.setting.fundId : null
  categoryId.value = read.setting?.categoryId ?? null
}

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await rental.getLendingInvoicing()
  if (isCurrent()) adopt(read)
})

const setting = computed(() => view.value?.setting ?? null)
const currentText = computed(() => {
  const current = setting.value
  if (!current) return ''
  const vat = current.vatLiable ? 'Vat' : 'NoVat'
  if (current.fundName == null) return t(`lendingRental.invoicingSetUp${vat}`, {holder: current.holderName})
  return t(`lendingRental.invoicingCurrent${vat}`, {
    fund: current.fundName, category: current.categoryName ?? '', holder: current.holderName,
  })
})
const chosenFund = computed(() => view.value?.funds.find(fund => fund.fundId === fundId.value) ?? null)
const savable = computed(() => chosenFund.value != null && categoryId.value != null)

async function save() {
  if (!chosenFund.value || categoryId.value == null) return
  actionFailure.value = null
  try {
    adopt(await rental.saveLendingInvoicing({
      accountId: chosenFund.value.accountId, fundId: chosenFund.value.fundId, categoryId: categoryId.value,
    }))
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
    throw e
  }
}

const stopping = useConfirmAction<true>({
  onConfirm: async () => adopt(await rental.clearLendingInvoicing()),
  failure: actionFailure,
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="rental-invoicing">
    <SubHeader>{{ t('lendingRental.invoicingTitle') }}</SubHeader>
    <MutedText tag="p">{{ t('lendingRental.invoicingHint') }}</MutedText>
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view" class="space-y-3">
        <p v-if="setting" data-testid="rental-invoicing-current">{{ currentText }}</p>
        <MutedText v-else tag="p" data-testid="rental-invoicing-none">{{ t('lendingRental.invoicingNone') }}</MutedText>
        <MutedText v-if="setting && !setting.keptByYou" tag="p">{{ t('lendingRental.invoicingNotKept') }}</MutedText>
        <template v-if="view.funds.length > 0">
          <div class="grid gap-3 sm:grid-cols-2">
            <div class="space-y-1">
              <FieldLabel :for="ids.fund">{{ t('lendingRental.invoicingFund') }}</FieldLabel>
              <SelectInput :id="ids.fund" v-model="fundId" class="w-full" data-testid="rental-invoicing-fund">
                <option :value="null">{{ t('lendingRental.invoicingChoose') }}</option>
                <option v-for="fund in view.funds" :key="fund.fundId" :value="fund.fundId">
                  {{ fund.fundName === fund.accountName ? fund.accountName : `${fund.accountName} · ${fund.fundName}` }}
                </option>
              </SelectInput>
            </div>
            <div class="space-y-1">
              <FieldLabel :for="ids.category">{{ t('lendingRental.invoicingCategory') }}</FieldLabel>
              <SelectInput :id="ids.category" v-model="categoryId" class="w-full" data-testid="rental-invoicing-category">
                <option :value="null">{{ t('lendingRental.invoicingChoose') }}</option>
                <option v-for="category in view.categories" :key="category.id" :value="category.id">{{ category.name }}</option>
              </SelectInput>
            </div>
          </div>
          <FieldHint>{{ t('lendingRental.invoicingFundHint') }}</FieldHint>
        </template>
        <MutedText v-else-if="!setting" tag="p">{{ t('lendingRental.invoicingNoFunds') }}</MutedText>
        <FailureAlert :failure="actionFailure"/>
        <ButtonRow align="end">
          <SecondaryButton v-if="setting" data-testid="rental-invoicing-stop" @click="stopping.request(true)">{{ t('lendingRental.invoicingStop') }}</SecondaryButton>
          <SaveButton v-if="view.funds.length > 0" :action="save" :disabled="!savable" data-testid="rental-invoicing-save">
            {{ t('lendingRental.invoicingSave') }}
          </SaveButton>
        </ButtonRow>
      </div>
    </AsyncSection>
    <ConfirmDeleteModal v-model="stopping.show.value" :title="t('lendingRental.invoicingStop')"
                        :message="t('lendingRental.invoicingStopConfirm')" :confirm-label="t('lendingRental.invoicingStop')"
                        confirm-test-id="rental-invoicing-stop-confirm" @confirm="stopping.confirm"/>
  </NeutralContainer>
</template>
