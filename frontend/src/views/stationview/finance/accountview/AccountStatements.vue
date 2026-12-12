/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {FinanceStatement} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'

/**
 * The statements of an account, each a link to its page: those still waiting for review, dated the day they were
 * read, and the done ones, the latest ten dated the day they were done, with more on request. Shown only while
 * there are any; failing to load them leaves the account page as it is, and a failed request for more shows why.
 */
const props = withDefaults(defineProps<{
  accountId: number
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const PAGE = 10

const {t} = useI18n()
const {stationTimezone} = useSession()
const open = ref<FinanceStatement[]>([])
const done = ref<FinanceStatement[]>([])
const moreDone = ref(false)

async function donePage(offset: number): Promise<FinanceStatement[]> {
  const page = await props.source.doneStatements(props.accountId, PAGE + 1, offset)
  moreDone.value = page.length > PAGE
  return page.slice(0, PAGE)
}

useAsyncLoader(async () => {
  const [loadedOpen, loadedDone] = await Promise.all([
    props.source.openStatements(props.accountId).catch(() => []),
    donePage(0).catch(() => []),
  ])
  open.value = loadedOpen
  done.value = loadedDone
})

const {running: loadingMore, failure: moreFailure, run: showMore} = useAsyncAction(async () => {
  done.value = [...done.value, ...await donePage(done.value.length)]
})
</script>

<template>
  <NeutralContainer v-if="open.length > 0 || done.length > 0" class="space-y-3" data-testid="finance-account-statements">
    <div v-if="open.length > 0" class="space-y-2" data-testid="finance-account-open-statements">
      <SubHeader>{{ t('finance.statements.openOnAccount') }}</SubHeader>
      <ul class="space-y-1">
        <li v-for="statement in open" :key="statement.id" class="flex flex-wrap items-center justify-between gap-2">
          <AppLink :href="source.statementHref(statement.id)" :data-testid="`finance-open-statement-${statement.id}`">
            {{ statement.fileName || t('finance.statements.unnamed') }}
          </AppLink>
          <MutedText tag="span" size="sm">{{ t('finance.statements.statementOn', {date: formatDate(statement.createdAt, stationTimezone)}) }}</MutedText>
        </li>
      </ul>
    </div>
    <div v-if="done.length > 0" class="space-y-2" data-testid="finance-account-done-statements">
      <SubHeader>{{ t('finance.statements.doneOnAccount') }}</SubHeader>
      <ul class="space-y-1">
        <li v-for="statement in done" :key="statement.id" class="flex flex-wrap items-center justify-between gap-2">
          <AppLink :href="source.statementHref(statement.id)" :data-testid="`finance-done-statement-${statement.id}`">
            {{ statement.fileName || t('finance.statements.unnamed') }}
          </AppLink>
          <MutedText tag="span" size="sm">{{ t('finance.statements.statementOn', {date: formatDate(statement.completedAt ?? statement.createdAt, stationTimezone)}) }}</MutedText>
        </li>
      </ul>
      <FailureAlert :failure="moreFailure"/>
      <SecondaryButton v-if="moreDone" :icon="['fas', 'chevron-down']" :disabled="loadingMore" data-testid="finance-done-statements-more"
                       @click="showMore()">
        {{ t('finance.statements.more') }}
      </SecondaryButton>
    </div>
  </NeutralContainer>
</template>
