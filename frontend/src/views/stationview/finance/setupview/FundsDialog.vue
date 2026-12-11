/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceAccount, FinanceFund, FinanceHolder, FundRequest, FundSetup} from '@/api/generated/schema'
import {createFund, listFundSetups, removeFund, setFundArchived, updateFund} from '@/api/finance'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {formatCents} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import FundForm from './FundForm.vue'
import AccountSharesDialog from './AccountSharesDialog.vue'

/**
 * The funds of one account, for whoever sets up the finances, with their holder and share of the opening balance.
 * Every account has its first fund, named after it and held by its holder; while it is the only one, a hint shows
 * that a second fund keeps the money of another holder apart. Funds are added, changed, archived and removed here,
 * the first fund staying in use. A fund is changed from its row and shared with partner stations, archived or
 * removed from its menu.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  account: FinanceAccount
  holders: readonly FinanceHolder[]
  choices: AudienceChoices
}>()

const {t} = useI18n()
const funds = ref<FundSetup[]>([])
const editing = ref<FundSetup | null>(null)
const adding = ref(false)
const sharing = ref<FinanceFund | null>(null)
const sharesOpen = ref(false)

function openShares(fund: FinanceFund) {
  sharing.value = fund
  sharesOpen.value = true
}

function holderName(id: number): string {
  return props.holders.find(holder => holder.id === id)?.name ?? ''
}

const load = useAsyncAction(async () => {
  funds.value = await listFundSetups(props.account.id)
})

const change = useAsyncAction(async (work: () => Promise<unknown>) => {
  await work()
  editing.value = null
  adding.value = false
  await load.run()
})

function save(request: FundRequest) {
  const target = editing.value
  void change.run(() => target ? updateFund(target.fund.id, request) : createFund(props.account.id, request))
}

watch(open, isOpen => {
  if (!isOpen) return
  editing.value = null
  adding.value = false
  void load.run()
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4" data-testid="finance-funds-dialog">
      <SubHeader>{{ t('finance.funds.title', {account: account.name}) }}</SubHeader>
      <FailureAlert :failure="load.failure.value ?? change.failure.value"/>
      <Alert v-if="funds.length === 1" variant="info" data-testid="finance-fund-add-hint">{{ t('finance.funds.addHint') }}</Alert>
      <ul class="divide-y divide-(--border)">
        <li v-for="(setup, index) in funds" :key="setup.fund.id" class="flex flex-wrap items-center justify-between gap-2 py-2" :data-testid="`finance-fund-${setup.fund.id}`">
          <span class="flex flex-col">
            <span class="flex items-center gap-2 font-medium">
              {{ setup.fund.name }}
              <SecondaryBadge v-if="setup.fund.archived">{{ t('finance.funds.archived') }}</SecondaryBadge>
            </span>
            <MutedText tag="span" size="sm">{{ holderName(setup.fund.holderId) }} · {{ t('finance.funds.openingShort', {amount: formatCents(setup.fund.openingBalanceCents)}) }}</MutedText>
          </span>
          <span class="flex items-center gap-1">
            <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-fund-edit-${setup.fund.id}`" @click="editing = setup; adding = false"/>
            <ActionsMenu :label="t('finance.funds.menu')" :test-id="`finance-fund-menu-${setup.fund.id}`">
              <DropdownMenuItem :icon="['fas', 'share-nodes']" :data-testid="`finance-fund-share-${setup.fund.id}`" @click="openShares(setup.fund)">
                {{ t('finance.funds.share') }}
              </DropdownMenuItem>
              <DropdownMenuItem v-if="index > 0" :icon="['fas', setup.fund.archived ? 'box-open' : 'box-archive']" :data-testid="`finance-fund-archive-${setup.fund.id}`"
                                @click="change.run(() => setFundArchived(setup.fund.id, !setup.fund.archived))">
                {{ setup.fund.archived ? t('finance.funds.unarchive') : t('finance.funds.archive') }}
              </DropdownMenuItem>
              <DropdownMenuItem v-if="index > 0" :icon="['fas', 'trash']" destructive :data-testid="`finance-fund-remove-${setup.fund.id}`"
                                @click="change.run(() => removeFund(setup.fund.id))">
                {{ t('common.delete') }}
              </DropdownMenuItem>
            </ActionsMenu>
          </span>
        </li>
      </ul>
      <FundForm v-if="editing || adding" :fund="editing" :holders="holders" :choices="choices" :busy="change.running.value"
                @save="save" @cancel="editing = null; adding = false"/>
      <SecondaryButton v-else :icon="['fas', 'plus']" data-testid="finance-fund-add" @click="adding = true">{{ t('finance.funds.add') }}</SecondaryButton>
    </div>
  </Modal>
  <AccountSharesDialog v-if="sharing" v-model="sharesOpen" :account="account" :fund="sharing"/>
</template>
