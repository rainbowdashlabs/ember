/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import type {EventBudget, FinanceDuesPlan} from '@/api/generated/schema'
import {listEventFees, listGroupFees} from '@/api/finance'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ProgressBar from '@/components/feedback/ProgressBar.vue'
import {formatCents} from '@/components/finance/money'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {formatDate, stationToday} from '@/util/format'
import DuesPlanDialog from '../../finance/duesview/DuesPlanDialog.vue'
import OwnDuesCard from '../../finance/overviewview/OwnDuesCard.vue'
import PartnerBillingsPanel from './partnerbilling/PartnerBillingsPanel.vue'
import {useEventFeeSetup} from '../eventshared/useEventFeeSetup'

/**
 * The fee of one appointment date: what the reader and those they look after owe for it, with the payment code,
 * and for readers of the account it is paid into, each payment request with how many paid. A date of a series is
 * asked its fee here by whoever edits the series and keeps the books of an account; a one-off appointment and an event
 * group set theirs in their editor. Everyone signed up for the date owes it.
 * Partner stations' members signed up are billed to their station with collective invoices below. A fee asked on an
 * appointment that spends a budget starts on the budget's account, fund and category.
 */
const props = defineProps<{
  eventId: number
  date: string
  eventName: string
  /**
   * Whether the reader asks a fee here, for one who edits a series: a series asks its fee per date on this page, while a
   * one-off appointment and an event group ask theirs in their editor.
   */
  canAsk: boolean
  /** The event group whose own fees the panel shows instead of the appointment date's. */
  eventGroupId?: number
  /** The heading of the panel, the fee's own where left out, such as the part of an event group it belongs to. */
  heading?: string
  /**
   * The budget the appointment spends as the page already loaded it, null while it loads or where there is none; left
   * out, the panel loads it itself.
   */
  budget?: EventBudget | null
}>()

const {t} = useI18n()
const router = useRouter()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const plans = ref<FinanceDuesPlan[]>([])
const asking = ref(false)

const setup = useEventFeeSetup(() => ({kind: 'event', id: props.eventId}), () => props.canAsk, () => props.budget)
const {reach, bookkeeping, partners, mayAsk, categories, choices, defaults} = setup
const event = computed(() => ({eventId: props.eventId, date: props.date, name: props.eventName}))

const {failure, reload} = useAsyncLoader(async () => {
  const fees = props.eventGroupId === undefined ? listEventFees(props.eventId, props.date) : listGroupFees(props.eventGroupId)
  const [loadedPlans] = await Promise.all([fees, setup.load()])
  plans.value = loadedPlans
})

async function asked(plan: FinanceDuesPlan) {
  await reload()
  await router.push({name: 'finance-dues-plan', params: {id: plan.id}})
}
</script>

<template>
  <div class="space-y-6">
    <FailureAlert :failure="failure"/>
    <OwnDuesCard :for-event="eventGroupId === undefined ? {eventId, date} : undefined" :for-group="eventGroupId"/>
    <NeutralContainer v-if="plans.length > 0 || mayAsk" class="space-y-3" data-testid="event-fee-panel">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <SubHeader>{{ heading ?? t('finance.dues.event.title') }}</SubHeader>
        <PrimaryButton v-if="mayAsk" :icon="['fas', 'plus']" data-testid="event-fee-ask" @click="asking = true">
          {{ t('finance.dues.event.ask') }}
        </PrimaryButton>
      </div>
      <MutedText v-if="plans.length === 0" tag="p" size="sm">{{ t('finance.dues.event.empty') }}</MutedText>
      <ul v-else class="divide-y divide-(--border)">
        <li v-for="plan in plans" :key="plan.id" class="space-y-1 py-2" :data-testid="`event-fee-${plan.id}`">
          <NuxtLink :to="{name: 'finance-dues-plan', params: {id: plan.id}}" class="flex flex-wrap items-center justify-between gap-2">
            <span class="flex flex-wrap items-center gap-2">
              <span class="font-medium">{{ plan.name }}</span>
              <InfoBadge v-if="plan.requestedFrom && plan.requestedFrom > today" :data-testid="`event-fee-not-asked-${plan.id}`">
                {{ t('finance.dues.event.notRequested', {date: formatDate(plan.requestedFrom)}) }}
              </InfoBadge>
            </span>
            <span class="font-mono">{{ formatCents(plan.amountCents) }}</span>
          </NuxtLink>
          <ProgressBar :value="plan.paidCount" :max="Math.max(plan.paidCount + plan.openCount, 1)" variant="success" size="sm" :label="plan.name"/>
          <MutedText tag="p" size="sm">{{ t('finance.dues.event.paidCount', {paid: plan.paidCount, total: plan.paidCount + plan.openCount}) }}</MutedText>
        </li>
      </ul>
      <MutedText tag="p" size="sm">{{ eventGroupId === undefined ? t('finance.dues.event.hint') : t('finance.dues.event.groupHint') }}</MutedText>
    </NeutralContainer>
    <PartnerBillingsPanel v-if="eventGroupId === undefined" :event-id="eventId" :date="date" :plans="plans"/>
    <DuesPlanDialog v-if="mayAsk" v-model="asking" :reach="reach" :plan="null" :accounts="bookkeeping" :partners="partners" :categories="categories" :choices="choices"
                    :today="today" :event="event" :defaults="defaults" :on-saved="asked"/>
  </div>
</template>
