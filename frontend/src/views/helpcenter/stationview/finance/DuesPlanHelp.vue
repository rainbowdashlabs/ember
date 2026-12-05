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
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {duesEntryColumns} from '@/views/stationview/finance/duesview/duesColumns'
import DuesEntryTable from '@/views/stationview/finance/duesview/DuesEntryTable.vue'
import {SAMPLE_DUES_ENTRIES, SAMPLE_TODAY} from './sampleFinance'

/**
 * One dues plan for the people who keep the books of its account: booking payments that add up, taking one
 * back, letting dues go, changing what one member owes, changing the plan and adding members. The sample sits
 * in an inert block.
 */
const {t} = useI18n()

const table = useDataTable<FinanceDuesEntry>({
  id: 'help-finance-dues-plan',
  rows: [...SAMPLE_DUES_ENTRIES],
  columns: computed(() => duesEntryColumns(t, false)),
  rowKey: entry => entry.id,
})

function keepsBooks(): boolean {
  return true
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeDuesPlan.title')" :subtitle="t('helpCenter.financeDuesPlan.subtitle')">
    <HelpSection :title="t('helpCenter.financeDuesPlan.whatIs')">
      <p>{{ t('helpCenter.financeDuesPlan.whatIsText') }}</p>
      <div inert>
        <DuesEntryTable :table="table" :today="SAMPLE_TODAY" :books-of="keepsBooks" :empty-message="t('finance.dues.entriesEmpty')"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDuesPlan.payTitle')">
      <p>{{ t('helpCenter.financeDuesPlan.payText') }}</p>
      <p>{{ t('helpCenter.financeDuesPlan.waiveText') }}</p>
      <p>{{ t('helpCenter.financeDuesPlan.invoiceText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDuesPlan.changeTitle')">
      <p>{{ t('helpCenter.financeDuesPlan.changeText') }}</p>
      <p>{{ t('helpCenter.financeDuesPlan.referenceText') }}</p>
      <p>{{ t('helpCenter.financeDuesPlan.raiseText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeDuesPlan.tip') }}</HelpTip>
  </HelpArticle>
</template>
