/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceAccount, FinanceFund, FinanceHolder, FundRequest, FundSetup} from '@/api/generated/schema'
import {createFund, listFundSetups, removeFund, setFundArchived, splitAccount, updateFund} from '@/api/finance'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {formatCents} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmAction} from '@/composables/useConfirmAction'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FundForm from './FundForm.vue'
import AccountSharesDialog from './AccountSharesDialog.vue'

/**
 * The funds of one account, for whoever sets up the finances. An account that is not split offers to split it: its
 * first fund then belongs to the account's holder and takes every booking and the opening balance. A split account
 * lists its funds with their holder and share of the opening balance; funds are added, changed, archived and removed
 * here, the first fund staying in use. A fund is shared with partner stations on its own from its row.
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

const {show: confirmingSplit, request: requestSplit, confirm: confirmSplit} = useConfirmAction<true>({
  onConfirm: () => change.run(() => splitAccount(props.account.id)),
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
      <template v-if="funds.length === 0">
        <Alert variant="info">{{ t('finance.funds.splitHint') }}</Alert>
        <PrimaryButton :icon="['fas', 'sitemap']" :disabled="change.running.value" data-testid="finance-fund-split" @click="requestSplit(true)">
          {{ t('finance.funds.split') }}
        </PrimaryButton>
      </template>
      <template v-else>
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
              <IconButton :icon="['fas', 'share-nodes']" :label="t('finance.funds.share')" :data-testid="`finance-fund-share-${setup.fund.id}`" @click="openShares(setup.fund)"/>
              <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-fund-edit-${setup.fund.id}`" @click="editing = setup; adding = false"/>
              <IconButton v-if="index > 0" :icon="['fas', setup.fund.archived ? 'box-open' : 'box-archive']"
                          :label="setup.fund.archived ? t('finance.funds.unarchive') : t('finance.funds.archive')" :data-testid="`finance-fund-archive-${setup.fund.id}`"
                          @click="change.run(() => setFundArchived(setup.fund.id, !setup.fund.archived))"/>
              <DeleteButton v-if="index > 0" :label="t('common.delete')" :data-testid="`finance-fund-remove-${setup.fund.id}`"
                            @click="change.run(() => removeFund(setup.fund.id))"/>
            </span>
          </li>
        </ul>
        <FundForm v-if="editing || adding" :fund="editing" :holders="holders" :choices="choices" :busy="change.running.value"
                  @save="save" @cancel="editing = null; adding = false"/>
        <SecondaryButton v-else :icon="['fas', 'plus']" data-testid="finance-fund-add" @click="adding = true">{{ t('finance.funds.add') }}</SecondaryButton>
      </template>
    </div>
  </Modal>
  <AccountSharesDialog v-if="sharing" v-model="sharesOpen" :account="account" :fund="sharing"/>
  <ConfirmDeleteModal v-model="confirmingSplit" :title="t('finance.funds.split')" :message="t('finance.funds.splitConfirm', {account: account.name})"
                      :confirm-label="t('finance.funds.split')" confirm-test-id="finance-fund-split-confirm" @confirm="confirmSplit"/>
</template>
