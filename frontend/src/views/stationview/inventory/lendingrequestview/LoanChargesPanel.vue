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
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as charges from '@/api/loanCharges'
import type {ChargesView, LoanCharge} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure, type Failure} from '@/util/failure'
import {formatCents} from '@/util/price'
import InvoicePositionsField from '@/views/stationview/finance/invoicesview/InvoicePositionsField.vue'
import {emptyPosition, positionComplete, positionRequests, type PositionDraft} from '@/views/stationview/finance/invoicesview/invoicePositions'

/**
 * What a loan to a guest or a member charges, written the way an invoice's positions are and totalled the way the
 * invoice will total them, beside the price the borrower was shown when asking. Below, on a guest's loan, the address
 * the invoice goes to; a member's invoice goes to the address on their record. The prices on the loan's lines become its first charges when it is approved.
 */
const props = defineProps<{
  requestId: number
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()
const addressId = useId()

const view = ref<ChargesView | null>(null)
const rows = ref<PositionDraft[]>([])
const address = ref('')
const actionFailure = ref<Failure | null>(null)

function draftOf(charge: LoanCharge, key: number): PositionDraft {
  return {
    key,
    text: charge.text,
    quantity: String(charge.quantity).replace('.', ','),
    unit: charge.unit ?? '',
    unitPriceCents: charge.unitPriceCents,
    vatRate: charge.vatRate,
  }
}

function adopt(read: ChargesView) {
  view.value = read
  rows.value = read.charges.map((charge, index) => draftOf(charge, index + 1))
  address.value = read.billingAddress ?? ''
}

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await charges.getLoanCharges(props.requestId)
  if (isCurrent()) adopt(read)
})

/** A row left entirely blank counts as no row, so the last charge can be removed by emptying it. */
function blank(row: PositionDraft): boolean {
  return row.text.trim() === '' && row.unitPriceCents === null && row.unit.trim() === ''
}

const filled = computed(() => rows.value.filter(row => !blank(row)))
const savable = computed(() => filled.value.every(positionComplete))

function startCharges() {
  rows.value = [emptyPosition(1)]
}

async function saveCharges() {
  if (!view.value) return
  actionFailure.value = null
  try {
    adopt(await charges.saveLoanCharges(props.requestId, positionRequests(filled.value, view.value.vatLiable)))
    emit('changed')
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
    throw e
  }
}

async function saveAddress() {
  actionFailure.value = null
  try {
    adopt(await charges.saveBillingAddress(props.requestId, address.value))
    emit('changed')
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
    throw e
  }
}
</script>

<template>
  <NeutralContainer class="mb-4 space-y-4" data-testid="loan-charges">
    <SubHeader>{{ t('loanCharges.title') }}</SubHeader>
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view" class="space-y-4">
        <MutedText v-if="view.estimateCents != null" tag="p" data-testid="loan-charges-estimate">
          {{ t('loanCharges.estimate', {amount: formatCents(view.estimateCents)}) }}
        </MutedText>
        <template v-if="rows.length > 0">
          <InvoicePositionsField v-if="view.editable" v-model="rows" :vat-liable="view.vatLiable"/>
          <ul v-else class="space-y-1 text-sm" data-testid="loan-charges-fixed">
            <li v-for="row in rows" :key="row.key">{{ row.quantity }} {{ row.unit }} {{ row.text }}</li>
          </ul>
        </template>
        <MutedText v-else tag="p" data-testid="loan-charges-none">{{ t('loanCharges.none') }}</MutedText>
        <MutedText v-if="!view.editable" tag="p">{{ t('loanCharges.fixed') }}</MutedText>
        <ButtonRow v-if="view.editable" align="end">
          <SecondaryButton v-if="rows.length === 0" data-testid="loan-charges-start" @click="startCharges">{{ t('loanCharges.add') }}</SecondaryButton>
          <SaveButton v-else :action="saveCharges" :disabled="!savable" data-testid="loan-charges-save">{{ t('loanCharges.save') }}</SaveButton>
        </ButtonRow>
        <div v-if="view.guestLoan" class="space-y-1">
          <FieldLabel :for="addressId">{{ t('loanCharges.billingAddress') }}</FieldLabel>
          <TextAreaInput :id="addressId" v-model="address" :rows="3" :maxlength="500" :disabled="!view.editable" data-testid="loan-charges-address"/>
          <MutedText tag="p">{{ t('loanCharges.billingAddressHint') }}</MutedText>
        </div>
        <FailureAlert :failure="actionFailure"/>
        <ButtonRow v-if="view.guestLoan && view.editable" align="end">
          <SaveButton :action="saveAddress" data-testid="loan-charges-address-save">{{ t('loanCharges.billingAddressSave') }}</SaveButton>
        </ButtonRow>
      </div>
    </AsyncSection>
  </NeutralContainer>
</template>
