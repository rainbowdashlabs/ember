/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import type {FinanceOwnDues} from '@/api/generated/schema'
import {getOwnDocumentFile, listOwnDues, ownDuesPaymentCodePath, reportDuesPaid, setOwnDuesAmount} from '@/api/finance'
import DuesAmountDialog from '../duesview/DuesAmountDialog.vue'
import {duesLeft} from '@/components/finance/dues'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {saveBlob} from '@/util/saveBlob'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import OwnDuesList from './OwnDuesList.vue'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * The reader's dues of every kind, membership fees, collections and participation fees, open and paid, with those of
 * the members in their care: what each asks of them, what they paid, and for open dues where to pay
 * them, with a payment code their banking app scans, filled with what is left. Where a plan lets members choose,
 * the member sets what they pay, at least what the plan asks of them. Dues with an invoice offer it to download. On an
 * appointment's page, only the fees asked for that date are shown, on an event group's page only the group's own,
 * and nothing when there are none; with `onlyWithDues`, as on the dashboard, the card is left out without dues as
 * well. Whether it shows is reported, so a panel around it can leave itself out.
 */
const props = defineProps<{
  /** The appointment date whose fees alone are shown. */
  forEvent?: {eventId: number; date: string}
  /** The event group whose own fees alone are shown. */
  forGroup?: number
  /** Whether the card is left out while the reader has no dues. */
  onlyWithDues?: boolean
}>()

const emit = defineEmits<{
  shown: [shown: boolean]
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const dues = ref<FinanceOwnDues[]>([])
const paying = ref<FinanceOwnDues | null>(null)
const codeOpen = ref(false)

const setting = ref<FinanceOwnDues | null>(null)
const amountOpen = ref(false)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const own = await listOwnDues()
  const event = props.forEvent
  const group = props.forGroup
  if (event) dues.value = own.filter(item => item.entry.sourceEventId === event.eventId && item.entry.sourceEventDate === event.date)
  else if (group !== undefined) dues.value = own.filter(item => item.entry.sourceGroupId === group)
  else dues.value = own
})

const shown = computed(() => (!props.forEvent && props.forGroup === undefined && !props.onlyWithDues)
  || dues.value.length > 0 || (props.onlyWithDues && !!failure.value))
watch(shown, value => emit('shown', value), {immediate: true})

function setAmount(own: FinanceOwnDues) {
  setting.value = own
  amountOpen.value = true
}

/** Takes back a report that dues are paid, so they show among the open payments again. */
const takeBack = useAsyncAction(async (own: FinanceOwnDues) => {
  await reportDuesPaid(own.entry.id, false)
  await reload()
})

const download = useAsyncAction(async (own: FinanceOwnDues) => {
  if (own.invoice) await saveBlob(await getOwnDocumentFile(own.invoice.documentId), `${own.invoice.reference}.pdf`)
})

function pay(own: FinanceOwnDues) {
  paying.value = own
  codeOpen.value = true
}
</script>

<template>
  <NeutralContainer v-if="shown" class="space-y-3" data-testid="finance-own-dues">
    <div class="flex items-center gap-1">
      <SubHeader>{{ forEvent || forGroup !== undefined ? t('finance.dues.event.ownTitle') : t('finance.dues.ownTitle') }}</SubHeader>
      <HintIcon :text="t('finance.dues.ownHint')"/>
    </div>
    <AsyncSection :loading="loading" :failure="failure" :empty="dues.length === 0" :empty-message="t('finance.dues.ownEmpty')" spinner-size="md">
      <FailureAlert :failure="download.failure.value ?? takeBack.failure.value"/>
      <OwnDuesList :dues="dues" :today="today" @pay="pay" @set-amount="setAmount" @download="download.run" @take-back="takeBack.run"/>
    </AsyncSection>
    <DuesAmountDialog v-model="amountOpen" :entry="setting?.entry ?? null" :minimum-cents="setting?.minimumCents ?? 1" :save="setOwnDuesAmount" own
                      :on-changed="reload"/>
    <PaymentCodeDialog v-if="paying" v-model="codeOpen" :path="ownDuesPaymentCodePath(paying.entry.id)" :payee="paying.payee"
                       :initial-amount-cents="duesLeft(paying.entry)" :initial-purpose="paying.purpose"/>
  </NeutralContainer>
</template>
