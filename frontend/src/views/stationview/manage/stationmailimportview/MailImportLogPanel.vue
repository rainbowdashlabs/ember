/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {mailImport} from '@/api'
import {wasImported} from '@/api/mailImport'
import {MailImportOutcome, MailLogTarget, type LogEntryResponse} from '@/api/generated/schema'
import {FailureKind} from '@/util/failure'
import {formatDateTime} from '@/util/format'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * What was looked at and what became of it.
 *
 * <p>This is the feature rather than a diagnostic. A rule that quietly imports nothing is the likeliest
 * complaint, and nothing else can answer it: every message that was looked at leaves a line here,
 * including the ones nothing was taken from.
 *
 * <p>Each reader gets the entries they may read: those of document rules with the right to read documents,
 * those of finance rules as one who sorts the finance inbox. A reader holding neither gets a sentence instead
 * of a failure, since setting up the mailboxes does not need the log. An attachment that became an invoice
 * leads to the invoice.
 */
const {t} = useI18n()

const entries = ref<LogEntryResponse[]>([])
const total = ref(0)
const page = ref(0)

const pageSize = 50
const pages = computed(() => Math.max(Math.ceil(total.value / pageSize), 1))

/**
 * Fetches a page of the log, and reports it when it cannot.
 *
 * <p>It used to empty the list on a failure, which reads on screen as a mailbox that has imported
 * nothing. The log exists to answer exactly that question, so a silent empty list is the one
 * outcome it must never show for a failure.
 */
const {loading: fetching, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const result = await mailImport.log(page.value, pageSize)
  if (!isCurrent()) return
  entries.value = result.entries
  total.value = result.total
}, {autoLoad: false})

/** Whether the server refused the log to this reader, which is a matter of rights and not a failure. */
const notYours = computed(() => failure.value?.kind === FailureKind.DENIED)

/** The spinner stands in for an empty list only; a page already on screen stays while the next one comes. */
const loading = computed(() => fetching.value && entries.value.length === 0)

/** Only one outcome produced a document; the rest are refusals of one kind or another. */
function badgeFor(entry: LogEntryResponse) {
  if (wasImported(entry.outcome)) return SuccessBadge
  if (entry.outcome === MailImportOutcome.FAILED || entry.outcome === MailImportOutcome.AUTHENTICATION_FAILED) {
    return ErrorBadge
  }
  return SecondaryBadge
}

watch(page, reload)
void reload()
</script>

<template>
  <NeutralContainer>
    <div class="space-y-3">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <SectionHeader class="!mb-0">{{ t('mailImport.log') }}</SectionHeader>
        <SecondaryButton :icon="['fas', 'rotate']" data-testid="log-refresh" @click="reload">
          {{ t('common.refresh') }}
        </SecondaryButton>
      </div>
      <MutedText size="sm" tag="p">{{ t('mailImport.logHint') }}</MutedText>

      <Spinner v-if="loading" size="sm"/>
      <MutedText v-else-if="notYours" size="sm" data-testid="log-not-yours">{{ t('mailImport.logNotYours') }}</MutedText>
      <FailureAlert v-else-if="failure" :failure="failure"/>
      <MutedText v-else-if="entries.length === 0" size="sm">{{ t('mailImport.logEmpty') }}</MutedText>

      <ul v-else class="space-y-2" data-testid="mail-import-log">
        <li v-for="entry in entries" :key="entry.id" class="border-b border-[var(--border)] pb-2 last:border-0">
          <div class="flex flex-wrap items-center gap-2">
            <component :is="badgeFor(entry)">{{ t(`mailImport.outcome.${entry.outcome}`) }}</component>
            <span class="text-sm break-words">{{ entry.attachmentName ?? entry.subject ?? t('mailImport.logPruned') }}</span>
            <SecondaryBadge v-if="entry.target === MailLogTarget.FINANCE_INBOX">{{ t('mailImport.rule.targetName.FINANCE_INBOX') }}</SecondaryBadge>
            <AppLink
                v-if="entry.invoiceId !== null"
                :href="`/station/finance/invoices/${entry.invoiceId}`"
                :icon="['fas', 'file-invoice-dollar']"
                :data-testid="`log-invoice-${entry.id}`"
            >{{ t('mailImport.openInvoice') }}</AppLink>
          </div>
          <MutedText size="sm" tag="p" class="break-words">
            {{ formatDateTime(entry.createdAt) }}
            <template v-if="entry.sender"> · {{ entry.sender }}</template>
            <template v-if="entry.ruleName"> · {{ entry.ruleName }}</template>
          </MutedText>
          <MutedText v-if="entry.reason" size="sm" tag="p" class="break-words whitespace-pre-wrap">
            {{ entry.reason }}
          </MutedText>
        </li>
      </ul>

      <ButtonRow v-if="pages > 1" align="center">
        <SecondaryButton :disabled="page === 0" @click="page -= 1">{{ t('common.previous') }}</SecondaryButton>
        <MutedText size="sm" class="text-center">{{ t('mailImport.pageOf', {page: page + 1, pages}) }}</MutedText>
        <SecondaryButton :disabled="page + 1 >= pages" @click="page += 1">{{ t('common.next') }}</SecondaryButton>
      </ButtonRow>
    </div>
  </NeutralContainer>
</template>
