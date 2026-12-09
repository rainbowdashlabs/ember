/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {fundLabel} from '@/components/finance/accounts'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {
  FinanceCategory,
  FinanceDuesEntry,
  FinanceDuesPlan,
  FinanceFund,
  FinanceReachedPartnerAccount,
  ReadableAccount,
  ReadableFund,
} from '@/api/generated/schema'
import {deleteDuesPlan, getDuesPlan, listCategories, listDuesEntries} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {bookableAccounts, booksTarget, type FinanceReachView, loadReach, targetHrefIn, targetNameIn} from '@/components/finance/reach'
import {localFinanceSource} from '@/components/finance/financeSource'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {duesKindOf} from '@/components/finance/dues'
import {formatCents} from '@/components/finance/money'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useSession} from '@/composables/useSession'
import {formatDate, stationToday} from '@/util/format'
import AddDuesMembersDialog from './duesview/AddDuesMembersDialog.vue'
import DuesEntriesPanel from './duesview/DuesEntriesPanel.vue'
import DuesPlanDialog from './duesview/DuesPlanDialog.vue'
import {usePermissions} from '@/composables/usePermissions'
import {StationModule, StationPermission} from '@/api/generated/schema'

/**
 * One dues plan: what it asks of whom, and how far each member has paid. Whoever keeps the books of its account
 * changes the plan, adds members and removes the plan while nothing was paid under it; the dues themselves are
 * handled in the entries panel. A period of a standing fee shows its dues the same way, leads to its fee, is corrected
 * in its amount, due date, rates and members raising, and takes no members by hand and no removal, since the fee's
 * payers decide who owes. Everybody else who reads the account
 * reads it as it stands. The account's name leads to the account for whoever reads it.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const planId = computed(() => Number(route.params.id))
const plan = ref<FinanceDuesPlan | null>(null)
const entries = ref<FinanceDuesEntry[]>([])
const accounts = ref<ReadableAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const editOpen = ref(false)
const addOpen = ref(false)

const myFunds = ref<ReadableFund[]>([])
const partners = ref<FinanceReachedPartnerAccount[]>([])
const {hasPermission, isModuleEnabled} = usePermissions()
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value, partners: partners.value, managesFinances: managesFinances.value}))
const bookkeeping = computed(() => bookableAccounts(reach.value))
const keepsBooks = computed(() => plan.value !== null && booksTarget(reach.value, plan.value))
const funds = ref<FinanceFund[]>([])
const fundsOfWhole = ref(true)
const accountName = computed(() => {
  const current = plan.value
  const gone = current !== null && current.accountId === null && current.partnerAccountId === null
  const name = current ? targetNameIn(reach.value, current) ?? (gone ? t('finance.dues.targetGone') : '') : ''
  const fund = funds.value.find(entry => entry.id === plan.value?.fundId)
  const namesFund = fund !== undefined && (funds.value.length > 1 || !fundsOfWhole.value)
  return namesFund ? fundLabel(name, fund.name) : name
})

const accountHref = computed(() => plan.value ? targetHrefIn(reach.value, plan.value) : undefined)

async function reloadPlan() {
  const [loadedPlan, loadedEntries] = await Promise.all([getDuesPlan(planId.value), listDuesEntries(planId.value)])
  plan.value = loadedPlan
  entries.value = loadedEntries
}

const {loading, failure} = useAsyncLoader(async () => {
  const [loadedReach] = await Promise.all([loadReach(), reloadPlan()])
  accounts.value = [...loadedReach.accounts]
  myFunds.value = [...loadedReach.funds]
  partners.value = [...(loadedReach.partners ?? [])]
  const accountId = plan.value?.accountId
  fundsOfWhole.value = true
  funds.value = accountId === undefined || accountId === null
    ? []
    : await localFinanceSource().funds(accountId).catch(() => {
      fundsOfWhole.value = false
      return myFunds.value.filter(entry => entry.account.id === accountId).map(entry => entry.fund)
    })
  if (keepsBooks.value) {
    const [loadedCategories, groups, tags, members] = await Promise.all([
      listCategories().catch(() => []), listGroups().catch(() => []), listChoosableTags().catch(() => []), listCompletions().catch(() => []),
    ])
    categories.value = loadedCategories
    choices.value = {groups, tags, members}
  }
})

const {show: deleteOpen, requestDelete, confirm: confirmDelete, failure: deleteFailure} = useConfirmDelete<FinanceDuesPlan>({
  onDelete: doomed => deleteDuesPlan(doomed.id),
  onSuccess: async () => { await router.push({name: 'finance-dues'}) },
})
</script>

<template>
  <ViewContent :title="plan?.name ?? t('pages.finance-dues-plan.title')" :subtitle="t('pages.finance-dues-plan.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="plan" class="space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <MutedText tag="p" data-testid="finance-dues-plan-facts">
            <AppLink v-if="accountHref" :href="accountHref" data-testid="finance-dues-plan-account-link">{{ accountName }}</AppLink>
            <template v-else>{{ accountName }}</template> · {{ plan.year }} · {{ t('finance.dues.dueOn', {date: formatDate(plan.dueOn)}) }} · {{ formatCents(plan.amountCents) }}
          </MutedText>
          <ButtonRow>
            <SecondaryButton v-if="plan.sourceEventId !== null && plan.sourceEventDate !== null" :icon="['fas', 'calendar']"
                             :to="{name: 'event-detail-date', params: {id: plan.sourceEventId, date: plan.sourceEventDate}}"
                             data-testid="finance-dues-plan-event">
              {{ t('finance.dues.event.toEvent', {date: formatDate(plan.sourceEventDate)}) }}
            </SecondaryButton>
            <SecondaryButton v-if="plan.feeId !== null" :icon="['fas', 'rotate']" :to="{name: 'finance-dues-fee', params: {id: plan.feeId}}"
                             data-testid="finance-dues-plan-fee">
              {{ t('finance.dues.fee.toFee') }}
            </SecondaryButton>
            <SecondaryButton :icon="['fas', 'chevron-left']" :to="{name: 'finance-dues'}">{{ t('finance.dues.back') }}</SecondaryButton>
          </ButtonRow>
        </div>
        <div v-if="keepsBooks && plan.feeId === null" class="flex items-center gap-2">
          <SecondaryButton :icon="['fas', 'user-plus']" data-testid="finance-dues-plan-add" @click="addOpen = true">{{ t('finance.dues.addMembers') }}</SecondaryButton>
          <ActionsMenu :label="t('finance.dues.planMenu')" test-id="finance-dues-plan-menu">
            <DropdownMenuItem :icon="['fas', 'pen']" data-testid="finance-dues-plan-edit" @click="editOpen = true">{{ t(`finance.dues.editPlan.${duesKindOf(plan)}`) }}</DropdownMenuItem>
            <DropdownMenuItem :icon="['fas', 'trash']" destructive data-testid="finance-dues-plan-delete" @click="requestDelete(plan)">
              {{ t(`finance.dues.deletePlan.${duesKindOf(plan)}`) }}
            </DropdownMenuItem>
          </ActionsMenu>
        </div>
        <SecondaryButton v-else-if="keepsBooks" :icon="['fas', 'pen']" data-testid="finance-dues-period-edit" @click="editOpen = true">
          {{ t('finance.dues.fee.editPeriod') }}
        </SecondaryButton>
        <FailureAlert :failure="deleteFailure"/>
        <DuesEntriesPanel :plan="plan" :entries="entries" :keeps-books="keepsBooks"
                          :today="today" :on-changed="reloadPlan"/>
      </div>
    </AsyncSection>
    <template v-if="plan">
      <DuesPlanDialog v-model="editOpen" :plan="plan" :accounts="bookkeeping" :partners="partners" :categories="categories" :choices="choices" :today="today"
                      :on-saved="reloadPlan"/>
      <AddDuesMembersDialog v-model="addOpen" :plan="plan" :choices="choices" :on-added="reloadPlan"/>
    </template>
    <ConfirmDeleteModal v-model="deleteOpen" :message="t('finance.dues.deleteConfirm')" confirm-test-id="finance-dues-plan-delete-confirm"
                        @confirm="confirmDelete"/>
  </ViewContent>
</template>
