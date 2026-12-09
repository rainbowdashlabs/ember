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
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ReimbursementList from './ReimbursementList.vue'
import ReimbursementDialog from './ReimbursementDialog.vue'
import {StationPermission, type FinanceAccount, type FinanceReimbursement} from '@/api/generated/schema'
import {getReimbursementReceipt, listOwnReimbursements, listReadableAccounts, withdrawReimbursement} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {usePermissions} from '@/composables/usePermissions'
import {saveBlob} from '@/util/saveBlob'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * The reader's reimbursements: what they asked back, where each stands and, for a rejected one, why. A new
 * one is filed here with its receipt, by whoever may file reimbursements; one still submitted can be changed or
 * withdrawn. Without the permission the card stays for the reimbursements the reader filed before, and is left
 * out once loading shows there are none.
 */
defineProps<{
  /** The station's time zone, which the days of filing are shown in; the reader's own where left out. */
  timezone?: string | null
}>()

const {t} = useI18n()
const {hasPermission} = usePermissions()
const mayFile = computed(() => hasPermission(StationPermission.FINANCE_REIMBURSE))
const reimbursements = ref<FinanceReimbursement[]>([])
const accounts = ref<FinanceAccount[]>([])
const dialogOpen = ref(false)
const editing = ref<FinanceReimbursement | null>(null)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [own, readable] = await Promise.all([listOwnReimbursements(), listReadableAccounts().catch(() => [])])
  reimbursements.value = own
  accounts.value = readable.map(entry => entry.account)
})

function openDialog(reimbursement: FinanceReimbursement | null) {
  editing.value = reimbursement
  dialogOpen.value = true
}

const receipt = useAsyncAction(async (reimbursement: FinanceReimbursement) => {
  await saveBlob(await getReimbursementReceipt(reimbursement.id), reimbursement.fileName ?? 'beleg')
})

const {show: withdrawOpen, request: requestWithdraw, confirm: confirmWithdraw, failure: withdrawFailure} = useConfirmAction<FinanceReimbursement>({
  onConfirm: reimbursement => withdrawReimbursement(reimbursement.id),
  onSuccess: () => reload(),
})
</script>

<template>
  <NeutralContainer v-if="mayFile || loading || failure || reimbursements.length > 0" class="space-y-3" data-testid="finance-own-reimbursements">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.reimbursements.ownTitle') }}</SubHeader>
        <HintIcon :text="t('finance.reimbursements.ownHint')"/>
      </div>
      <PrimaryButton v-if="mayFile" :icon="['fas', 'plus']" data-testid="finance-reimbursement-create" @click="openDialog(null)">
        {{ t('finance.reimbursements.create') }}
      </PrimaryButton>
    </div>
    <FailureAlert :failure="withdrawFailure ?? receipt.failure.value"/>
    <AsyncSection :loading="loading" :failure="failure" :empty="reimbursements.length === 0" :empty-message="t('finance.reimbursements.ownEmpty')"
                  spinner-size="md">
      <ReimbursementList :reimbursements="reimbursements" :timezone="timezone" @edit="openDialog" @withdraw="requestWithdraw" @receipt="receipt.run"/>
    </AsyncSection>
    <ReimbursementDialog v-model="dialogOpen" :reimbursement="editing" :accounts="accounts" :on-saved="reload"/>
    <ConfirmDeleteModal v-model="withdrawOpen" :message="t('finance.reimbursements.withdrawConfirm')" :confirm-label="t('finance.reimbursements.withdraw')"
                        confirm-test-id="finance-reimbursement-withdraw-confirm" @confirm="confirmWithdraw"/>
  </NeutralContainer>
</template>
