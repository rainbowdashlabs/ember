/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import YearStepper from '@/components/finance/YearStepper.vue'
import type {BookingLine} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {bookingColumns} from '@/views/stationview/finance/accountview/bookings'
import AccountActions from '@/views/stationview/finance/accountview/AccountActions.vue'
import AccountHeader from '@/views/stationview/finance/accountview/AccountHeader.vue'
import BookingTable from '@/views/stationview/finance/accountview/BookingTable.vue'
import SummaryCards from '@/views/stationview/finance/accountview/SummaryCards.vue'
import YearClosePanel from '@/views/stationview/finance/accountview/YearClosePanel.vue'
import {SAMPLE_BOOKINGS, SAMPLE_CATEGORIES, SAMPLE_READABLE, SAMPLE_SUMMARY, SAMPLE_YEAR_STATE} from './sampleFinance'

/**
 * The page of one account: the year shown, what the account held and took in it, its bookings, and
 * what whoever keeps the books does on it. Every sample sits in an inert block.
 */
const {t} = useI18n()
const readable = SAMPLE_READABLE[0]

const table = useDataTable<BookingLine>({
  id: 'help-finance-bookings',
  rows: SAMPLE_BOOKINGS,
  columns: computed(() => bookingColumns(t, SAMPLE_CATEGORIES)),
  rowKey: line => line.booking.id,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeAccount.title')" :subtitle="t('helpCenter.financeAccount.subtitle')">
    <HelpSection :title="t('helpCenter.financeAccount.whatIs')">
      <p>{{ t('helpCenter.financeAccount.whatIsText') }}</p>
      <div inert class="space-y-3">
        <AccountHeader v-if="readable" :readable="readable" :opening-on="SAMPLE_SUMMARY.openingOn"/>
        <YearStepper :model-value="2026" :start-month="1" :span="SAMPLE_SUMMARY"/>
      </div>
      <p>{{ t('helpCenter.financeAccount.yearText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccount.summaryTitle')">
      <p>{{ t('helpCenter.financeAccount.summaryText') }}</p>
      <div inert>
        <SummaryCards :summary="SAMPLE_SUMMARY"/>
      </div>
      <p>{{ t('helpCenter.financeAccount.closedText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccount.bookingsTitle')">
      <p>{{ t('helpCenter.financeAccount.bookingsText') }}</p>
      <div inert>
        <BookingTable :table="table"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccount.bookkeeperTitle')">
      <p>{{ t('helpCenter.financeAccount.bookText') }}</p>
      <div inert>
        <AccountActions editable/>
      </div>
      <p>{{ t('helpCenter.financeAccount.payeeText') }}</p>
      <p>{{ t('helpCenter.financeAccount.transferText') }}</p>
      <p>{{ t('helpCenter.financeAccount.editText') }}</p>
      <p>{{ t('helpCenter.financeAccount.receiptText') }}</p>
      <p>{{ t('helpCenter.financeAccount.openingText') }}</p>
      <p>{{ t('helpCenter.financeAccount.statementText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccount.fundsTitle')">
      <p>{{ t('helpCenter.financeAccount.fundsText') }}</p>
      <p>{{ t('helpCenter.financeAccount.fundsRecordsText') }}</p>
      <p>{{ t('helpCenter.financeAccount.fundsMoveText') }}</p>
      <p>{{ t('helpCenter.financeAccount.openItemsText') }}</p>
      <p>{{ t('helpCenter.financeAccount.expectedText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccount.yearCloseTitle')">
      <p>{{ t('helpCenter.financeAccount.yearCloseText') }}</p>
      <p>{{ t('helpCenter.financeAccount.yearCloseChecksText') }}</p>
      <div v-if="readable" inert>
        <YearClosePanel :account-id="readable.account.id" :account-name="readable.account.name" :state="SAMPLE_YEAR_STATE"
                        :year="SAMPLE_YEAR_STATE.year" keeps-books :manages-finances="false" :on-changed="() => undefined"/>
      </div>
      <p>{{ t('helpCenter.financeAccount.yearReportText') }}</p>
      <p>{{ t('helpCenter.financeAccount.fundReportText') }}</p>
      <p>{{ t('helpCenter.financeAccount.holderReportText') }}</p>
      <p>{{ t('helpCenter.financeAccount.reopenText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeAccount.tip') }}</HelpTip>
  </HelpArticle>
</template>
