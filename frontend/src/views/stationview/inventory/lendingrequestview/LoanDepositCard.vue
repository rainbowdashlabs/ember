/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DecimalInput from '@/components/input/number/DecimalInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as lending from '@/api/lending'
import {LendingStatus, type LoanDeposit} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {formatDateTime} from '@/util/format'
import {centsOf, formatCents} from '@/util/price'

/**
 * The deposit of a loan to a member or a guest, for its lending managers: what it asks, whether it was taken in, and
 * once settled what went back and what was kept and why. From the loan's agreement on, a receipt forgotten at the
 * handout after the return too, the deposit is marked as taken in, or not; once held it is settled at the return or
 * when the loan is withdrawn, all of it back or a part kept with a reason, which becomes a charge of the loan unless
 * the loan is invoiced already. That a kept part is not on the invoice shows right after settling; afterwards the
 * loan's messages keep it.
 */
const props = defineProps<{
  requestId: number
  status: LendingStatus
  deposit: LoanDeposit
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()
const keptId = useId()
const reasonId = useId()

const RECEIVING: readonly LendingStatus[] = [LendingStatus.APPROVED, LendingStatus.LENT, LendingStatus.RETURNED, LendingStatus.CLOSED]
const SETTLING: readonly LendingStatus[] = [LendingStatus.LENT, LendingStatus.RETURNED, LendingStatus.CLOSED, LendingStatus.DECLINED]

const current = ref<LoanDeposit>(props.deposit)
const settling = ref(false)
const kept = ref<number | undefined>(undefined)
const reason = ref('')
const notCharged = ref(false)

const settled = computed(() => current.value.returnedCents != null || current.value.keptCents != null)
const received = computed(() => current.value.receivedAt != null)
const mayReceive = computed(() => !settled.value && RECEIVING.includes(props.status))
const maySettle = computed(() => received.value && !settled.value && SETTLING.includes(props.status))
const keptCents = computed(() => centsOf(kept.value) ?? 0)

const receiving = useAsyncAction(async (value: boolean) => {
  current.value = await lending.setDepositReceived(props.requestId, value)
  emit('changed')
})

const settlement = useAsyncAction(async (keep: boolean) => {
  const done = await lending.settleDeposit(props.requestId, keep ? keptCents.value : 0, keep ? reason.value : '')
  current.value = done.deposit
  notCharged.value = done.keptNotCharged
  settling.value = false
  emit('changed')
})
</script>

<template>
  <NeutralContainer class="mb-4 space-y-2" data-testid="loan-deposit-card">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <SubHeader>{{ t('lendingDeposit.title', {amount: formatCents(current.cents)}) }}</SubHeader>
      <SuccessBadge v-if="settled" data-testid="loan-deposit-settled">
        <AppIcon :icon="['fas', 'check']" class="mr-1"/>{{ t('lendingDeposit.settled') }}
      </SuccessBadge>
      <InfoBadge v-else-if="received" data-testid="loan-deposit-held">
        <AppIcon :icon="['fas', 'hand-holding-dollar']" class="mr-1"/>{{ t('lendingDeposit.held') }}
      </InfoBadge>
      <SecondaryBadge v-else data-testid="loan-deposit-open">{{ t('lendingDeposit.open') }}</SecondaryBadge>
    </div>
    <MutedText v-if="received && current.receivedAt" tag="p" size="sm">
      {{ t('lendingDeposit.receivedAt', {time: formatDateTime(current.receivedAt)}) }}
    </MutedText>
    <MutedText v-if="settled" tag="p" size="sm" data-testid="loan-deposit-result">
      {{ t('lendingDeposit.result', {returned: formatCents(current.returnedCents ?? 0), kept: formatCents(current.keptCents ?? 0)}) }}
      <template v-if="current.note"> {{ t('lendingDeposit.reason', {reason: current.note}) }}</template>
    </MutedText>
    <Alert v-if="notCharged" variant="info" data-testid="loan-deposit-not-charged">{{ t('lendingDeposit.notCharged') }}</Alert>
    <FailureAlert :failure="receiving.failure.value ?? settlement.failure.value"/>
    <div v-if="settling" class="space-y-3 rounded-theme border border-(--border) p-3" data-testid="loan-deposit-settle-form">
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
        <div class="space-y-1">
          <FieldLabel :for="keptId">{{ t('lendingDeposit.kept') }}</FieldLabel>
          <DecimalInput :id="keptId" v-model="kept" data-testid="loan-deposit-kept"/>
        </div>
        <div class="space-y-1">
          <FieldLabel :for="reasonId">{{ t('lendingDeposit.reasonLabel') }}</FieldLabel>
          <TextInput :id="reasonId" v-model="reason" :placeholder="t('lendingDeposit.reasonPlaceholder')" data-testid="loan-deposit-reason"/>
        </div>
      </div>
      <ButtonRow align="end">
        <SecondaryButton @click="settling = false">{{ t('common.cancel') }}</SecondaryButton>
        <SecondaryButton :disabled="settlement.running.value || keptCents <= 0 || !reason.trim()" data-testid="loan-deposit-keep"
                         @click="settlement.run(true)">
          {{ t('lendingDeposit.keep', {amount: formatCents(keptCents)}) }}
        </SecondaryButton>
        <PrimaryButton :disabled="settlement.running.value" data-testid="loan-deposit-return-all" @click="settlement.run(false)">
          {{ t('lendingDeposit.returnAll') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
    <ButtonRow v-else-if="mayReceive || maySettle">
      <SecondaryButton v-if="mayReceive" :icon="['fas', received ? 'rotate-left' : 'hand-holding-dollar']" :disabled="receiving.running.value"
                       data-testid="loan-deposit-receive" @click="receiving.run(!received)">
        {{ t(received ? 'lendingDeposit.notReceived' : 'lendingDeposit.receive') }}
      </SecondaryButton>
      <PrimaryButton v-if="maySettle" :icon="['fas', 'scale-balanced']" data-testid="loan-deposit-settle" @click="settling = true">
        {{ t('lendingDeposit.settle') }}
      </PrimaryButton>
    </ButtonRow>
  </NeutralContainer>
</template>
