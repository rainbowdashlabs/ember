/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import type {FinanceFund, FinanceYearState, ReportableHolder} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatCents} from '@/components/finance/money'
import {yearBlockers, yearReportName} from '@/components/finance/yearClose'
import {useHolderReport} from '@/components/finance/useHolderReport'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useSession} from '@/composables/useSession'
import {formatDateTime} from '@/util/format'
import {saveBlob} from '@/util/saveBlob'
import CloseYearDialog from './CloseYearDialog.vue'
import ReopenYearDialog from './ReopenYearDialog.vue'

/**
 * The close of one financial year of an account: whether it is closed, what keeps it from being closed, and the
 * year report for the cash auditors. Whoever keeps the books closes the year; whoever sets up the finances opens
 * a closed one again. Everybody who reads the account downloads the report, as a PDF or as a ZIP with the
 * bookings and the paid invoices. The year of an account a partner station shares is closed and reopened by
 * that station only, so here it is read and its report downloaded. A reader of one fund only gets no state of the
 * account's year, so the panel then offers the fund's report alone. Where the reader reads everything the holder of
 * the account or fund holds, the holder's report is offered as well.
 */
const props = withDefaults(defineProps<{
  accountId: number
  accountName: string
  /** Where the account's year stands, or null for a reader of one fund only, who is offered the reports alone. */
  state: FinanceYearState | null
  /** The financial year shown. */
  year: number
  /** Whether the reader keeps the account's books, which closes the year. */
  keepsBooks: boolean
  /** Whether the reader sets up the finances, which reopens a closed year. */
  managesFinances: boolean
  onChanged: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
  /** The fund the page shows, whose year report is drawn instead of the whole account's. */
  fund?: FinanceFund | null
  /** The holder of the account or fund whose report the reader may draw, or null. */
  holder?: ReportableHolder | null
}>(), {source: () => localFinanceSource(), fund: null, holder: null})

const {t} = useI18n()
const {stationTimezone} = useSession()
const closing = ref(false)
const closes = computed(() => props.keepsBooks && props.source.closeYear !== undefined)
const reopening = ref(false)
const blockers = computed(() => props.state ? yearBlockers(props.state) : [])
const holderReport = useHolderReport()

const download = useAsyncAction(async (kind: 'report' | 'archive') => {
  const blob = await props.source.yearReport(props.accountId, props.year, kind, props.fund?.id ?? null)
  const name = props.fund ? `${props.accountName} ${props.fund.name}` : props.accountName
  await saveBlob(blob, yearReportName(name, t('finance.yearClose.fileWord'), props.year, kind))
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-year-close">
    <SectionHeader class="!mb-0">{{ t(state ? 'finance.yearClose.title' : 'finance.yearClose.reportTitle', {year}) }}</SectionHeader>
    <template v-if="state">
      <MutedText v-if="state.closed" tag="p" data-testid="finance-year-closed">
        {{ t('finance.yearClose.closedOn', {when: formatDateTime(state.closedAt, stationTimezone), who: state.closedBy ?? t('finance.yearClose.unknown')}) }}
        <template v-if="state.countedCents !== null"> · {{ t('finance.yearClose.countedWas', {amount: formatCents(state.countedCents)}) }}</template>
      </MutedText>
      <ul v-else-if="blockers.length > 0" class="list-disc space-y-1 pl-5 text-sm" data-testid="finance-year-blockers">
        <li v-for="blocker in blockers" :key="blocker">
          {{ t(`finance.yearClose.blocker.${blocker}`, {year: state.earlierOpenYear ?? '', count: state.inboxInvoices}) }}
        </li>
      </ul>
      <MutedText v-else tag="p" data-testid="finance-year-ready">
        {{ t('finance.yearClose.ready', {amount: formatCents(state.closingCents)}) }}
      </MutedText>
    </template>
    <ButtonRow>
      <PrimaryButton v-if="state && closes && !state.closed" :disabled="blockers.length > 0" :icon="['fas', 'lock']"
                     data-testid="finance-year-close-open" @click="closing = true">
        {{ t('finance.yearClose.close') }}
      </PrimaryButton>
      <SecondaryButton v-if="state && managesFinances && state.closed && !state.laterClosed" :icon="['fas', 'lock-open']"
                       data-testid="finance-year-reopen-open" @click="reopening = true">
        {{ t('finance.yearClose.reopen') }}
      </SecondaryButton>
      <SecondaryButton :icon="['fas', 'file-pdf']" :disabled="download.running.value" data-testid="finance-year-report"
                       @click="download.run('report')">
        {{ t('finance.yearClose.report') }}
      </SecondaryButton>
      <SecondaryButton :icon="['fas', 'box-archive']" :disabled="download.running.value" data-testid="finance-year-archive"
                       @click="download.run('archive')">
        {{ t('finance.yearClose.archive') }}
      </SecondaryButton>
      <SecondaryButton v-if="holder" :icon="['fas', 'file-lines']" :disabled="holderReport.running.value" data-testid="finance-year-holder-report"
                       @click="holderReport.run(holder, year)">
        {{ t('finance.yearClose.holderReport', {name: holder.name}) }}
      </SecondaryButton>
    </ButtonRow>
    <FailureAlert :failure="download.failure.value ?? holderReport.failure.value"/>
    <div v-if="state && state.reopenings.length > 0" class="space-y-1" data-testid="finance-year-reopenings">
      <MutedText tag="p" size="sm" class="font-medium">{{ t('finance.yearClose.history') }}</MutedText>
      <MutedText v-for="(entry, index) in state.reopenings" :key="index" tag="p" size="sm">
        {{ t('finance.yearClose.reopened', {when: formatDateTime(entry.reopenedAt, stationTimezone), who: entry.reopenedBy ?? t('finance.yearClose.unknown'), reason: entry.reason}) }}
      </MutedText>
    </div>
    <CloseYearDialog v-if="state && closes" v-model="closing" :account-id="accountId" :state="state" :on-closed="onChanged" :source="source"/>
    <ReopenYearDialog v-if="state && managesFinances" v-model="reopening" :account-id="accountId" :year="state.year" :on-reopened="onChanged"/>
  </NeutralContainer>
</template>
