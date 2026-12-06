/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import type {FinanceDonationYear, FinanceOwnReceipt} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import OwnReceiptChip from './OwnReceiptChip.vue'
import ReceiptBlockerHint from './ReceiptBlockerHint.vue'

/**
 * What one donor gave one holder in one year: the sum, a badge with the part no receipt confirms yet or that all of
 * it is confirmed, the receipts issued so far to save, and the button that draws a receipt for the rest. Where no
 * receipt can be drawn, a short line shows why.
 */
defineProps<{
  year: FinanceDonationYear
  /** The names of the profile fields the donor's address is read from and that are empty. */
  missingFields: readonly string[]
  /** Set while a receipt is being drawn, so a second one is not asked for. */
  issuing?: boolean
}>()

const emit = defineEmits<{
  issue: []
  download: [receipt: FinanceOwnReceipt]
}>()

const {t} = useI18n()
</script>

<template>
  <li class="space-y-2 py-2" :data-testid="`finance-donation-${year.holderId}-${year.year}`">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <div class="flex min-w-0 flex-wrap items-center gap-2">
        <span class="font-medium">{{ year.year }}</span>
        <MutedText size="sm">{{ year.holderName }}</MutedText>
        <InfoBadge v-if="year.unconfirmedCents > 0" data-testid="finance-donation-unconfirmed">
          {{ t('finance.donations.unconfirmed', {amount: formatCents(year.unconfirmedCents)}) }}
        </InfoBadge>
        <SuccessBadge v-else data-testid="finance-donation-confirmed">{{ t('finance.donations.allConfirmed') }}</SuccessBadge>
      </div>
      <div class="flex items-center gap-2">
        <span class="font-mono" data-testid="finance-donation-total">{{ formatCents(year.totalCents) }}</span>
        <PrimaryButton v-if="year.canIssue" :icon="['fas', 'file-signature']" :disabled="issuing" data-testid="finance-donation-issue" @click="emit('issue')">
          {{ t('finance.donations.issue') }}
        </PrimaryButton>
      </div>
    </div>
    <ReceiptBlockerHint v-if="!year.canIssue && year.blocker" :blocker="year.blocker" :missing-fields="missingFields"/>
    <ul v-if="year.receipts.length > 0" class="flex flex-wrap gap-2">
      <OwnReceiptChip v-for="receipt in year.receipts" :key="receipt.id" :receipt="receipt" @download="emit('download', receipt)"/>
    </ul>
  </li>
</template>
