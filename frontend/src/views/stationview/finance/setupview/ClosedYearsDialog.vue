/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {listClosedYears} from '@/api/finance'
import type {FinanceAccount, FinanceClosedYear} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {financialYearLabel} from '@/components/finance/financialYear'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useSession} from '@/composables/useSession'
import {formatDateTime} from '@/util/format'
import ReopenYearDialog from '../accountview/ReopenYearDialog.vue'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * The closed financial years of an account, for whoever sets up the finances, who may not read the account
 * itself: when and by whom each year was closed, without any amount, and reopening the latest one.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  account: FinanceAccount | null
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const years = ref<FinanceClosedYear[]>([])
const reopening = ref<FinanceClosedYear | null>(null)
const reopenOpen = ref(false)

const {running: loading, failure, run: load} = useAsyncAction(async () => {
  if (!props.account) return
  years.value = await listClosedYears(props.account.id)
})

function labelOf(year: FinanceClosedYear): string {
  return financialYearLabel(year.year, Number(year.start.slice(5, 7)))
}

function reopen(year: FinanceClosedYear) {
  reopening.value = year
  reopenOpen.value = true
}

watch(open, isOpen => {
  if (!isOpen) return
  years.value = []
  void load()
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.setup.accounts.closedYearsTitle', {name: account?.name ?? ''}) }}</SubHeader>
        <HintIcon :text="t('finance.setup.accounts.closedYearsHint')"/>
      </div>
      <FailureAlert :failure="failure"/>
      <EmptyState v-if="!loading && years.length === 0" :message="t('finance.setup.accounts.closedYearsEmpty')"/>
      <ul v-else class="divide-y divide-(--border)">
        <li v-for="year in years" :key="year.year" class="flex flex-wrap items-center justify-between gap-2 py-2"
            :data-testid="`finance-closed-year-${year.year}`">
          <div class="min-w-0">
            <p class="font-medium">{{ labelOf(year) }}</p>
            <MutedText tag="p" size="sm">
              {{ t('finance.yearClose.closedOn', {when: formatDateTime(year.closedAt, stationTimezone), who: year.closedBy ?? t('finance.yearClose.unknown')}) }}
            </MutedText>
          </div>
          <SecondaryButton v-if="year.latest" :icon="['fas', 'lock-open']" :data-testid="`finance-closed-year-reopen-${year.year}`"
                           @click="reopen(year)">
            {{ t('finance.yearClose.reopen') }}
          </SecondaryButton>
        </li>
      </ul>
      <ButtonRow align="end">
        <SecondaryButton @click="open = false">{{ t('common.close') }}</SecondaryButton>
      </ButtonRow>
    </div>
    <ReopenYearDialog v-if="account && reopening" v-model="reopenOpen" :account-id="account.id" :year="reopening.year" :on-reopened="load"/>
  </Modal>
</template>
