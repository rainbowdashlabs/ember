/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {duesEntryColumns} from '@/views/stationview/finance/duesview/duesColumns'
import DuesEntryTable from '@/views/stationview/finance/duesview/DuesEntryTable.vue'
import FeeFacts from '@/views/stationview/finance/duesfeeview/FeeFacts.vue'
import FeeYearSwitcher from '@/views/stationview/finance/duesfeeview/FeeYearSwitcher.vue'
import {SAMPLE_DUES_FEES, SAMPLE_DUES_PERIOD, SAMPLE_PERIOD_ENTRIES, SAMPLE_SETUPS, SAMPLE_TODAY} from './sampleFinance'

/**
 * One standing fee for the people who keep the books of its account: what it asks every year, the year switcher, a
 * period's dues with a member who left, letting dues go instead of removing them, and changing, archiving and
 * removing the fee. The samples sit in inert blocks.
 */
const {t} = useI18n()
const fee = SAMPLE_DUES_FEES[0]
const chosen = ref<number | null>(SAMPLE_DUES_PERIOD.id)
const targetName = SAMPLE_SETUPS.find(setup => setup.account.id === fee?.accountId)?.account.name ?? ''

const table = useDataTable<FinanceDuesEntry>({
  id: 'help-finance-dues-fee',
  rows: [...SAMPLE_PERIOD_ENTRIES],
  columns: computed(() => duesEntryColumns(t, false)),
  rowKey: entry => entry.id,
})

function keepsBooks(): boolean {
  return true
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeDuesFee.title')" :subtitle="t('helpCenter.financeDuesFee.subtitle')">
    <HelpSection :title="t('helpCenter.financeDuesFee.whatIs')">
      <p>{{ t('helpCenter.financeDuesFee.whatIsText') }}</p>
      <div v-if="fee" inert class="space-y-3">
        <FeeFacts :fee="fee" :target-name="targetName" :period="SAMPLE_DUES_PERIOD"/>
        <FeeYearSwitcher v-model="chosen" :periods="fee.periods"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDuesFee.periodTitle')">
      <p>{{ t('helpCenter.financeDuesFee.periodText') }}</p>
      <div inert>
        <DuesEntryTable :table="table" :today="SAMPLE_TODAY" :books-of="keepsBooks" period :empty-message="t('finance.dues.entriesEmpty')"/>
      </div>
      <p>{{ t('helpCenter.financeDuesFee.leftText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDuesFee.changeTitle')">
      <p>{{ t('helpCenter.financeDuesFee.changeText') }}</p>
      <p>{{ t('helpCenter.financeDuesFee.periodChangeText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeDuesFee.tip') }}</HelpTip>
  </HelpArticle>
</template>
