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
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import type {FinanceOwnDues} from '@/api/generated/schema'
import {listOwnDues, ownDuesPaymentCodePath, setOwnDuesAmount} from '@/api/finance'
import DuesAmountDialog from '../duesview/DuesAmountDialog.vue'
import {duesLeft} from '@/components/finance/dues'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import OwnDuesList from './OwnDuesList.vue'

/**
 * The reader's membership dues: what each plan asks of them, what they paid, and for open dues where to pay
 * them, with a payment code their banking app scans, filled with what is left. Where a plan lets members choose,
 * the member sets what they pay, at least what the plan asks of them.
 */
const {t} = useI18n()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const dues = ref<FinanceOwnDues[]>([])
const paying = ref<FinanceOwnDues | null>(null)
const codeOpen = ref(false)

const setting = ref<FinanceOwnDues | null>(null)
const amountOpen = ref(false)

const {loading, failure, reload} = useAsyncLoader(async () => {
  dues.value = await listOwnDues()
})

function setAmount(own: FinanceOwnDues) {
  setting.value = own
  amountOpen.value = true
}

function pay(own: FinanceOwnDues) {
  paying.value = own
  codeOpen.value = true
}
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-own-dues">
    <SubHeader>{{ t('finance.dues.ownTitle') }}</SubHeader>
    <MutedText tag="p" size="sm">{{ t('finance.dues.ownHint') }}</MutedText>
    <AsyncSection :loading="loading" :failure="failure" :empty="dues.length === 0" :empty-message="t('finance.dues.ownEmpty')" spinner-size="md">
      <OwnDuesList :dues="dues" :today="today" @pay="pay" @set-amount="setAmount"/>
    </AsyncSection>
    <DuesAmountDialog v-model="amountOpen" :entry="setting?.entry ?? null" :minimum-cents="setting?.minimumCents ?? 1" :save="setOwnDuesAmount" own
                      :on-changed="reload"/>
    <PaymentCodeDialog v-if="paying" v-model="codeOpen" :path="ownDuesPaymentCodePath(paying.entry.id)" :payee="paying.payee"
                       :initial-amount-cents="duesLeft(paying.entry)" :initial-purpose="paying.purpose"/>
  </NeutralContainer>
</template>
