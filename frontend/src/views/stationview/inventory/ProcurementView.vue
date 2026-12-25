/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import {StationModule, StationPermission, type Inventory, type MemberWithName, type ProcurementResponse} from '@/api/generated/schema'
import { finance, procurement, inventory, stationMembers } from '@/api'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { useInventoryRoutes } from '@/composables/useInventoryRoutes'
import { useConfirmDelete } from '@/composables/useConfirmDelete'
import { useQueryHighlight } from '@/composables/useQueryHighlight'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import { describeFailure } from '@/util/failure'
import ProcurementList from './procurementview/ProcurementList.vue'
import ProcurementCreateModal from './procurementview/ProcurementCreateModal.vue'
import ProcurementStockModal from './procurementview/ProcurementStockModal.vue'
import ProcurementTotals from './procurementview/ProcurementTotals.vue'
import ProcurementCosts from './procurementview/ProcurementCosts.vue'
import ProcurementInvoiceModal from './procurementview/ProcurementInvoiceModal.vue'
import ProcurementBulkInvoiceModal from './procurementview/ProcurementBulkInvoiceModal.vue'
import ProcurementSelectionBar from './procurementview/ProcurementSelectionBar.vue'
import {costsOf, keptFilter, totalKeyOf, totalsOf, type CostYear} from './procurementview/orderTotals'
import {financialYearOf} from '@/components/finance/financialYear'
import {todayIsoDate} from '@/util/format'

const { t } = useI18n()
const routes = useInventoryRoutes()
const { hasPermission, isModuleEnabled } = useSession()
const canManageProcurement = computed(() => hasPermission(StationPermission.INVENTORY_PROCUREMENT))

/**
 * Whether invoices are named from the station's finances. An association's own orders are kept apart from any
 * station's finances, so its page leaves them out.
 */
const withFinances = computed(() => !!routes.member && isModuleEnabled(StationModule.FINANCE))

const entries = ref<ProcurementResponse[]>([])
const inventories = ref<Inventory[]>([])
const members = ref<MemberWithName[]>([])

/** The financial year the costs are summed up for: the station's current one, or the calendar year without finances. */
const costYear = ref<CostYear>({year: financialYearOf(todayIsoDate(), 1), startMonth: 1})

const showCreateModal = ref(false)

const {highlightId, reveal: revealEntry} = useQueryHighlight('entry')

/**
 * The orders, what may be ordered, and who they can be for.
 *
 * <p>An entry can name the person it is for, and an association orders for a station rather than for
 * anybody, so it neither offers the choice nor is allowed to ask who there is.
 */
const {loading, failure} = useAsyncLoader(async () => {
  const [e, inv, m, settings] = await Promise.all([
    procurement.listProcurement(),
    inventory.listInventories(),
    routes.member ? stationMembers.listMembers().catch(() => []) : Promise.resolve([]),
    withFinances.value ? finance.getFinanceSettings().catch(() => null) : Promise.resolve(null),
  ])
  if (settings) costYear.value = {year: settings.currentYear, startMonth: settings.yearStartMonth}
  entries.value = e
  inventories.value = inv
  members.value = m
})

watch(loading, busy => { if (!busy) void revealEntry() })

/**
 * What may be ordered more of: only an inventory holding one thing in many copies.
 *
 * "Three more" needs something to be three more of, which a drawer holding a laminator and a toy
 * fire engine does not have, so it is not offered rather than being offered and then refused.
 */
const orderableInventories = computed(() => inventories.value.filter(i => i.homogeneous))

/**
 * Fetches the orders again after one was settled or struck out, and reports a stale screen rather than a
 * failed change: the change is written by then, and a reader shown otherwise makes it twice.
 */
async function reloadEntries() {
  try {
    entries.value = await procurement.listProcurement()
  } catch (e) {
    failure.value = {...describeFailure(e, t), message: t('failure.staleAfterAction')}
  }
}

async function fulfillEntry(id: number) {
  failure.value = null
  try {
    await procurement.fulfill(id)
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  await reloadEntries()
}

/** Strikes an order out, after asking unless shift is held. */
const {show: showDeleteEntry, requestDelete: deleteEntry, confirm: confirmDeleteEntry} = useConfirmDelete<number>({
  onDelete: async id => {
    failure.value = null
    await procurement.deleteProcurement(id)
  },
  onSuccess: () => reloadEntries(),
  failure,
})

const stockEntry = ref<ProcurementResponse | null>(null)
const showStockModal = ref(false)

/** Offers the pieces in storage that would settle this order. */
function openFromStock(entry: ProcurementResponse) {
  stockEntry.value = entry
  showStockModal.value = true
}

function onCreated() {
  void reloadEntries()
}

/** Marks an order ordered, or puts it back to planned. */
async function setOrdered(id: number, ordered: boolean) {
  failure.value = null
  try {
    await (ordered ? procurement.markOrdered(id) : procurement.markPlanned(id))
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  await reloadEntries()
}

const priceEntry = ref<ProcurementResponse | null>(null)
const showPriceModal = ref(false)

/** Opens the price and the invoice of an order. */
function openPrice(entry: ProcurementResponse) {
  priceEntry.value = entry
  showPriceModal.value = true
}

/** Whether orders can be chosen to name one invoice together, which takes managing orders and the finances. */
const selectable = computed(() => canManageProcurement.value && withFinances.value)
const selectedIds = ref<number[]>([])
const showBulkInvoiceModal = ref(false)

/** Lets the chosen orders go and reads the orders again once one invoice was named for all of them. */
function onBulkInvoice() {
  selectedIds.value = []
  void reloadEntries()
}

const totals = computed(() => totalsOf(entries.value))
const costs = computed(() => costsOf(entries.value, costYear.value))
const totalFilter = ref<string | null>(null)
watch(totals, current => { totalFilter.value = keptFilter(totalFilter.value, current) })
const shownEntries = computed(() => totalFilter.value === null
    ? entries.value
    : entries.value.filter(entry => totalKeyOf(entry) === totalFilter.value))

</script>

<template>
  <ViewContent
      :title="t('pages.inventory-procurement.title')"
      :subtitle="t('pages.inventory-procurement.subtitle')"
  >
    <slot name="before"/>

    <div class="space-y-6">
      <div class="flex items-center justify-end">
        <PrimaryButton
            v-if="canManageProcurement"
            :icon="['fas', 'plus']"
            data-testid="procurement-create"
            @click="showCreateModal = true"
        >
          {{ t('procurement.create') }}
        </PrimaryButton>
      </div>

      <AsyncSection
        :empty="entries.length === 0"
        :empty-message="t('procurement.empty')"
        :failure="failure"
        :loading="loading"
      >
        <ProcurementTotals v-model="totalFilter" :totals="totals" class="mb-6"/>
        <ProcurementCosts :costs="costs" :year="costYear" class="mb-6"/>
        <ProcurementSelectionBar
          v-if="selectable && selectedIds.length > 0"
          :count="selectedIds.length"
          class="mb-3"
          @invoice="showBulkInvoiceModal = true"
          @clear="selectedIds = []"
        />
        <ProcurementList
          v-model:selected="selectedIds"
          :selectable="selectable"
          :entries="shownEntries"
          :can-manage-procurement="canManageProcurement"
          :with-finances="withFinances"
          :highlight-id="highlightId"
          @fulfill="fulfillEntry"
          @ordered="setOrdered"
          @from-stock="openFromStock"
          @delete="deleteEntry"
          @price="openPrice"
        />
      </AsyncSection>
    </div>

    <ProcurementStockModal
      v-if="stockEntry"
      v-model="showStockModal"
      :entry="stockEntry"
      @issued="reloadEntries"
    />

    <ProcurementInvoiceModal
      v-if="priceEntry"
      v-model="showPriceModal"
      :entry="priceEntry"
      :with-finances="withFinances"
      @changed="reloadEntries"
    />

    <ProcurementBulkInvoiceModal
      v-if="showBulkInvoiceModal"
      v-model="showBulkInvoiceModal"
      :procurement-ids="selectedIds"
      @changed="onBulkInvoice"
    />

    <ProcurementCreateModal
      v-model="showCreateModal"
      :inventories="orderableInventories"
      :members="members"
      @created="onCreated"
    />

    <ConfirmDeleteModal
      v-model="showDeleteEntry"
      :message="t('procurement.deleteConfirm')"
      @confirm="confirmDeleteEntry"
    />
  </ViewContent>
</template>
