/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import {
  StationModule,
  StationPermission,
  type FinanceCategory,
  type FinanceDuesEntry,
  type FinanceDuesFee,
  type FinanceDuesPlan,
  type FinanceReachedPartnerAccount,
  type ReadableAccount,
  type ReadableFund,
} from '@/api/generated/schema'
import {
  archiveDuesFee,
  deleteDuesFee,
  getDuesFee,
  getDuesPlan,
  getFinanceSettings,
  listCategories,
  listDuesEntries,
  reactivateDuesFee,
} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {currentPeriod} from '@/components/finance/duesFees'
import {bookableAccounts, booksOn, booksTarget, loadReach, targetNameIn, type FinanceReachView} from '@/components/finance/reach'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import DuesEntriesPanel from './duesview/DuesEntriesPanel.vue'
import DuesFeeDialog from './duesview/DuesFeeDialog.vue'
import DuesPlanDialog from './duesview/DuesPlanDialog.vue'
import FeeFacts from './duesfeeview/FeeFacts.vue'
import FeeYearSwitcher from './duesfeeview/FeeYearSwitcher.vue'

/**
 * One standing fee: what it asks every year, and its periods, the current one first with the earlier years behind a
 * year switcher. A period's dues show as a plan's do, and are let go rather than removed, since the fee's payers
 * decide who owes; a mistake in a period is corrected on the period, since a change of the fee reaches the next one
 * only. Whoever keeps the books of the fee's target changes it, archives it or takes it back into use, and
 * removes it while it opened no period.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const feeId = computed(() => Number(route.params.id))
const fee = ref<FinanceDuesFee | null>(null)
const chosen = ref<number | null>(null)
const period = ref<FinanceDuesPlan | null>(null)
const entries = ref<FinanceDuesEntry[]>([])
const accounts = ref<ReadableAccount[]>([])
const myFunds = ref<ReadableFund[]>([])
const partners = ref<FinanceReachedPartnerAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const startMonth = ref(1)
const editOpen = ref(false)
const periodEditOpen = ref(false)

const {hasPermission, isModuleEnabled} = usePermissions()
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value, partners: partners.value, managesFinances: managesFinances.value}))
const keepsBooks = computed(() => fee.value !== null && booksTarget(reach.value, fee.value))
const targetName = computed(() => (fee.value ? targetNameIn(reach.value, fee.value) : undefined) ?? t('finance.dues.targetGone'))

function keepsWholeOf(accountId: number | null): boolean {
  return accountId !== null && booksOn({accounts: accounts.value, funds: []}, accountId, null)
}

async function loadPeriod(planId: number | null) {
  if (planId === null) {
    period.value = null
    entries.value = []
    return
  }
  const [loadedPeriod, loadedEntries] = await Promise.all([getDuesPlan(planId), listDuesEntries(planId)])
  period.value = loadedPeriod
  entries.value = loadedEntries
}

async function reloadFee() {
  fee.value = await getDuesFee(feeId.value)
  if (!fee.value.periods.some(each => each.planId === chosen.value)) chosen.value = currentPeriod(fee.value)?.planId ?? null
  await loadPeriod(chosen.value)
}

const {loading, failure} = useAsyncLoader(async () => {
  const [loadedReach, settings] = await Promise.all([loadReach(), getFinanceSettings().catch(() => null), reloadFee()])
  accounts.value = [...loadedReach.accounts]
  myFunds.value = [...loadedReach.funds]
  partners.value = [...(loadedReach.partners ?? [])]
  startMonth.value = settings?.yearStartMonth ?? 1
  if (keepsBooks.value) {
    const [loadedCategories, groups, tags, members] = await Promise.all([
      listCategories().catch(() => []), listGroups().catch(() => []), listChoosableTags().catch(() => []), listCompletions().catch(() => []),
    ])
    categories.value = loadedCategories
    choices.value = {groups, tags, members}
  }
})

const switching = useAsyncAction(loadPeriod)
watch(chosen, (planId, before) => {
  if (before !== null && planId !== before) void switching.run(planId)
})

const togglingArchive = useAsyncAction(async (current: FinanceDuesFee) => {
  fee.value = current.active ? await archiveDuesFee(current.id) : await reactivateDuesFee(current.id)
})

const {show: deleteOpen, requestDelete, confirm: confirmDelete, failure: deleteFailure} = useConfirmDelete<FinanceDuesFee>({
  onDelete: doomed => deleteDuesFee(doomed.id),
  onSuccess: async () => { await router.push({name: 'finance-dues'}) },
})
</script>

<template>
  <ViewContent :title="fee?.name ?? t('pages.finance-dues-fee.title')" :subtitle="t('pages.finance-dues-fee.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="fee" class="space-y-4">
        <div class="flex flex-wrap items-start justify-between gap-2">
          <FeeFacts :fee="fee" :target-name="targetName" :period="period"/>
          <div class="flex items-center gap-2">
            <ActionsMenu v-if="keepsBooks" :label="t('finance.dues.fee.menu')" test-id="finance-dues-fee-menu">
              <DropdownMenuItem v-if="fee.active" :icon="['fas', 'pen']" data-testid="finance-dues-fee-edit" @click="editOpen = true">
                {{ t('finance.dues.fee.edit') }}
              </DropdownMenuItem>
              <DropdownMenuItem :icon="['fas', fee.active ? 'box-archive' : 'rotate-left']" data-testid="finance-dues-fee-archive"
                                @click="togglingArchive.run(fee)">
                {{ fee.active ? t('finance.dues.fee.archive') : t('finance.dues.fee.reactivate') }}
              </DropdownMenuItem>
              <DropdownMenuItem v-if="fee.periods.length === 0" :icon="['fas', 'trash']" destructive data-testid="finance-dues-fee-delete"
                                @click="requestDelete(fee)">
                {{ t('finance.dues.fee.delete') }}
              </DropdownMenuItem>
            </ActionsMenu>
            <SecondaryButton :icon="['fas', 'chevron-left']" :to="{name: 'finance-dues'}">{{ t('finance.dues.back') }}</SecondaryButton>
          </div>
        </div>
        <FailureAlert :failure="deleteFailure ?? togglingArchive.failure.value ?? switching.failure.value"/>
        <EmptyState v-if="fee.periods.length === 0" :message="t('finance.dues.fee.noPeriod')" data-testid="finance-dues-fee-no-period"/>
        <template v-else>
          <div class="flex flex-wrap items-center justify-between gap-2">
            <FeeYearSwitcher v-model="chosen" :periods="fee.periods"/>
            <SecondaryButton v-if="keepsBooks && period" :icon="['fas', 'pen']" data-testid="finance-dues-period-edit" @click="periodEditOpen = true">
              {{ t('finance.dues.fee.editPeriod') }}
            </SecondaryButton>
          </div>
          <DuesEntriesPanel v-if="period" :plan="period" :entries="entries" :keeps-books="keepsBooks" :keeps-whole-of="keepsWholeOf"
                            :start-month="startMonth" :today="today" :on-changed="reloadFee"/>
        </template>
      </div>
    </AsyncSection>
    <DuesFeeDialog v-if="fee" v-model="editOpen" :fee="fee" :accounts="bookableAccounts(reach)" :partners="partners" :categories="categories"
                   :choices="choices" :today="today" :on-saved="reloadFee"/>
    <DuesPlanDialog v-if="period" v-model="periodEditOpen" :plan="period" :accounts="bookableAccounts(reach)" :partners="partners"
                    :categories="categories" :choices="choices" :today="today" :on-saved="reloadFee"/>
    <ConfirmDeleteModal v-model="deleteOpen" :message="t('finance.dues.fee.deleteConfirm')" confirm-test-id="finance-dues-fee-delete-confirm"
                        @confirm="confirmDelete"/>
  </ViewContent>
</template>
