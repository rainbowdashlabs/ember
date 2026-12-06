/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import HintIcon from '@/components/typography/HintIcon.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {FinanceDonationYear, FinanceDonorDonations, FinanceOwnDonations, FinanceOwnReceipt} from '@/api/generated/schema'
import {getOwnDonations, getOwnReceiptFile, issueOwnReceipt} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {saveBlob} from '@/util/saveBlob'
import OwnDonationsList from './OwnDonationsList.vue'

/**
 * What the reader and the children they look after donated, per holder and year, with the receipts issued so far.
 * Where donations are not confirmed yet, the reader draws the receipt here, with themselves as donor also for a
 * child, and saves it right away. The card is left out while nobody of them has donated anything.
 */
const {t} = useI18n()
const donations = ref<FinanceOwnDonations | null>(null)
const issued = ref<FinanceOwnReceipt | null>(null)

const {failure, reload} = useAsyncLoader(async () => {
  donations.value = await getOwnDonations()
})

const hasDonations = computed(() => donations.value?.donors.some(donor => donor.years.length > 0) ?? false)

const download = useAsyncAction(async (receipt: FinanceOwnReceipt) => {
  await saveBlob(await getOwnReceiptFile(receipt.id), `${receipt.reference}.pdf`)
})

const issue = useAsyncAction(async (donor: FinanceDonorDonations, year: FinanceDonationYear) => {
  issued.value = null
  issued.value = await issueOwnReceipt({holderId: year.holderId, year: year.year, memberId: donor.ward ? donor.memberId : null})
  await reload()
})

function saveIssued() {
  if (issued.value) void download.run(issued.value)
}
</script>

<template>
  <NeutralContainer v-if="failure || hasDonations" class="space-y-3" data-testid="finance-own-donations">
    <div class="flex items-center gap-1">
      <SubHeader>{{ t('finance.donations.ownTitle') }}</SubHeader>
      <HintIcon :text="t('finance.donations.ownHint')"/>
    </div>
    <FailureAlert :failure="failure ?? issue.failure.value ?? download.failure.value"/>
    <Alert v-if="issued" variant="success" data-testid="finance-donation-issued">
      <div class="flex flex-wrap items-center gap-2">
        <span>{{ t('finance.donations.issued', {reference: issued.reference}) }}</span>
        <SecondaryButton :icon="['fas', 'download']" data-testid="finance-donation-issued-download" @click="saveIssued">
          {{ t('finance.documents.download') }}
        </SecondaryButton>
      </div>
    </Alert>
    <OwnDonationsList v-if="donations" :donations="donations" :issuing="issue.running.value" @issue="issue.run" @download="download.run"/>
  </NeutralContainer>
</template>
