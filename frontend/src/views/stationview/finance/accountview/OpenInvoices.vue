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
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {InvoiceStatus, type InvoiceView} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {isOverdue} from '@/components/finance/invoices'
import {formatCents} from '@/components/finance/money'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate} from '@/util/format'

/**
 * The invoices waiting to be paid from or into an account, each a link to the invoice, the overdue
 * ones with their due date in red. Shown only while there are any; failing to load them leaves the
 * account page as it is.
 */
const props = withDefaults(defineProps<{
  accountId: number
  today: string
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const {t} = useI18n()
const invoices = ref<InvoiceView[]>([])
const open = computed(() => invoices.value.filter(view => view.invoice.accountId === props.accountId && view.invoice.status === InvoiceStatus.OPEN))

useAsyncLoader(async () => {
  invoices.value = await props.source.invoices().catch(() => [])
})
</script>

<template>
  <NeutralContainer v-if="open.length > 0" class="space-y-2" data-testid="finance-account-open-invoices">
    <SubHeader>{{ t('finance.invoices.openOnAccount', {count: open.length}) }}</SubHeader>
    <ul class="space-y-1">
      <li v-for="view in open" :key="view.invoice.id" class="flex flex-wrap items-center justify-between gap-2">
        <AppLink :href="source.invoiceHref(view.invoice.id)">{{ view.invoice.counterpartyName || view.title }}</AppLink>
        <span class="flex items-center gap-3">
          <MutedText v-if="view.invoice.dueDate" tag="span" size="sm" :class="isOverdue(view.invoice, today) ? 'font-semibold text-error' : ''">
            {{ t('finance.invoices.dueOn', {date: formatDate(view.invoice.dueDate)}) }}
          </MutedText>
          <span class="font-mono">{{ view.invoice.amountCents === null ? '' : formatCents(view.invoice.amountCents) }}</span>
        </span>
      </li>
    </ul>
  </NeutralContainer>
</template>
