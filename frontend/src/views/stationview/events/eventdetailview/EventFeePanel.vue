/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ProgressBar from '@/components/feedback/ProgressBar.vue'
import type {EventBudget, FinanceCategory, FinanceDuesPlan, FinanceFund} from '@/api/generated/schema'
import {getEventBudget, listCategories, listEventFees, listFunds} from '@/api/finance'
import {feeDefaultsOf} from '@/components/finance/eventBudgets'
import {bookableAccounts, bookablePartners, booksOn, loadReach, NO_REACH, type FinanceReachView} from '@/components/finance/reach'
import {listGroups} from '@/api/memberGroups'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {formatCents} from '@/components/finance/money'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import DuesPlanDialog from '../../finance/duesview/DuesPlanDialog.vue'
import OwnDuesCard from '../../finance/overviewview/OwnDuesCard.vue'
import PartnerBillingsPanel from './partnerbilling/PartnerBillingsPanel.vue'

/**
 * The fee of one appointment date: what the reader and those they look after owe for it, with the payment code,
 * and for readers of the account it is paid into, each payment request with how many paid. Whoever edits the
 * appointment and keeps the books of an account asks a fee here; everyone signed up for the date then owes it.
 * Partner stations' members signed up are billed to their station with collective invoices below. A fee asked on an
 * appointment that spends a budget starts on the budget's account, fund and category.
 */
const props = defineProps<{
  eventId: number
  date: string
  eventName: string
  canEditEvent: boolean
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
const reach = ref<FinanceReachView>(NO_REACH)
const categories = ref<FinanceCategory[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const asking = ref(false)
const loadedBudget = ref<EventBudget | null>(null)
const budget = computed(() => props.budget === undefined ? loadedBudget.value : props.budget)
const keptFunds = ref<FinanceFund[]>([])

const bookkeeping = computed(() => bookableAccounts(reach.value))
const partners = computed(() => bookablePartners(reach.value))
const mayAsk = computed(() => props.canEditEvent && (bookkeeping.value.length > 0 || partners.value.length > 0))
const event = computed(() => ({eventId: props.eventId, date: props.date, name: props.eventName}))
const defaults = computed(() => feeDefaultsOf(budget.value, bookkeeping.value, keptFunds.value, categories.value))

watch([() => budget.value?.budget?.budget.accountId ?? null, reach], async ([accountId]) => {
  keptFunds.value = accountId === null
    ? []
    : (await listFunds(accountId).catch(() => [])).filter(fund => booksOn(reach.value, accountId, fund.id))
}, {immediate: true})

const {failure, reload} = useAsyncLoader(async () => {
  const [loadedPlans, loadedReach] = await Promise.all([listEventFees(props.eventId, props.date), loadReach()])
  plans.value = loadedPlans
  reach.value = loadedReach
  if (mayAsk.value && categories.value.length === 0) {
    const [loadedCategories, groups, ownBudget] = await Promise.all([
      listCategories().catch(() => []),
      listGroups().catch(() => []),
      props.budget === undefined ? getEventBudget({kind: 'event', id: props.eventId}).catch(() => null) : Promise.resolve(null),
    ])
    categories.value = loadedCategories
    choices.value = {groups, tags: [], members: []}
    loadedBudget.value = ownBudget
  }
})

async function asked(plan: FinanceDuesPlan) {
  await reload()
  await router.push({name: 'finance-dues-plan', params: {id: plan.id}})
}
</script>

<template>
  <div class="space-y-6">
    <FailureAlert :failure="failure"/>
    <OwnDuesCard :for-event="{eventId, date}"/>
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
            <span class="font-medium">{{ plan.name }}</span>
            <span class="font-mono">{{ formatCents(plan.amountCents) }}</span>
          </NuxtLink>
          <ProgressBar :value="plan.paidCount" :max="Math.max(plan.paidCount + plan.openCount, 1)" variant="success" size="sm" :label="plan.name"/>
          <MutedText tag="p" size="sm">{{ t('finance.dues.event.paidCount', {paid: plan.paidCount, total: plan.paidCount + plan.openCount}) }}</MutedText>
        </li>
      </ul>
      <MutedText tag="p" size="sm">{{ t('finance.dues.event.hint') }}</MutedText>
    </NeutralContainer>
    <PartnerBillingsPanel :event-id="eventId" :date="date" :plans="plans"/>
    <DuesPlanDialog v-if="mayAsk" v-model="asking" :plan="null" :accounts="bookkeeping" :partners="partners" :categories="categories" :choices="choices"
                    :today="today" :event="event" :defaults="defaults" :on-saved="asked"/>
  </div>
</template>
