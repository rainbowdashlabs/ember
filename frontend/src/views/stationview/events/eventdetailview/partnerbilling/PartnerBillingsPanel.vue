/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import PartnerSignUpBadge from '@/components/finance/PartnerSignUpBadge.vue'
import type {FinanceDuesPlan, PartnerBilling} from '@/api/generated/schema'
import {listPartnerBillings} from '@/api/finance'
import {describeFailure, type Failure} from '@/util/failure'
import CollectiveInvoiceDialog from './CollectiveInvoiceDialog.vue'

/**
 * The accepted sign-ups of partner stations' members to one appointment date, per fee and partner station: those not
 * billed yet, and those on a collective invoice with where it stands, or signed off since billing. Whoever keeps the
 * books of the fee's fund bills the partner station with one collective invoice; organisers see the states only.
 */
const props = defineProps<{
  eventId: number
  date: string
  /** The fees of the date the reader reads, whose amount each position starts at. */
  plans: readonly FinanceDuesPlan[]
}>()

const {t} = useI18n()
const billings = ref<PartnerBilling[]>([])
const failure = ref<Failure | null>(null)
const billing = ref<PartnerBilling | null>(null)
const billOpen = ref(false)
let asked = 0

async function load() {
  const request = ++asked
  failure.value = null
  try {
    const loaded = await listPartnerBillings(props.eventId, props.date)
    if (request === asked) billings.value = loaded
  } catch (e) {
    if (request !== asked) return
    billings.value = []
    failure.value = describeFailure(e, t)
  }
}

watch(() => [props.eventId, props.date] as const, load, {immediate: true})

function amountOf(planId: number): number {
  return props.plans.find(plan => plan.id === planId)?.amountCents ?? 0
}

function bill(chosen: PartnerBilling) {
  billing.value = chosen
  billOpen.value = true
}
</script>

<template>
  <NeutralContainer v-if="billings.length > 0 || failure" class="space-y-3" data-testid="partner-billings">
    <SubHeader>{{ t('finance.dues.partner.title') }}</SubHeader>
    <FailureAlert :failure="failure"/>
    <div v-for="group in billings" :key="`${group.planId}-${group.partnerId}`" class="space-y-2"
         :data-testid="`partner-billing-${group.planId}-${group.partnerId}`">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <span class="font-medium">{{ t('finance.dues.partner.group', {plan: group.planName, partner: group.partnerName}) }}</span>
        <PrimaryButton v-if="group.mayBill" compact :icon="['fas', 'file-invoice-dollar']" :data-testid="`partner-billing-bill-${group.planId}-${group.partnerId}`"
                       @click="bill(group)">
          {{ t('finance.dues.partner.bill') }}
        </PrimaryButton>
      </div>
      <ul class="divide-y divide-(--border) text-sm">
        <li v-for="(signUp, index) in group.signUps" :key="signUp.registrationId ?? `gone-${index}`" class="flex flex-wrap items-center justify-between gap-2 py-1">
          <span>{{ signUp.name }}</span>
          <span class="flex items-center gap-2">
            <AppLink v-if="signUp.invoiceId !== null && group.keepsBooks" :href="`/station/finance/invoices/${signUp.invoiceId}`" class="text-xs">
              {{ t('finance.dues.partner.invoice') }}
            </AppLink>
            <PartnerSignUpBadge :state="signUp.state"/>
          </span>
        </li>
      </ul>
    </div>
    <MutedText tag="p" size="sm">{{ t('finance.dues.partner.hint') }}</MutedText>
    <CollectiveInvoiceDialog v-model="billOpen" :event-id="eventId" :date="date" :billing="billing" :amount-cents="billing ? amountOf(billing.planId) : 0"
                             :on-issued="load"/>
  </NeutralContainer>
</template>
