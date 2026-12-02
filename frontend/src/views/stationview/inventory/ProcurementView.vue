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
import {StationPermission, type Inventory, type MemberWithName, type ProcurementResponse} from '@/api/generated/schema'
import { procurement, inventory, stationMembers } from '@/api'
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
import {keptFilter, totalKeyOf, totalsOf} from './procurementview/orderTotals'

const { t } = useI18n()
const routes = useInventoryRoutes()
const { hasPermission } = useSession()
const canManageProcurement = computed(() => hasPermission(StationPermission.INVENTORY_PROCUREMENT))

const entries = ref<ProcurementResponse[]>([])
const inventories = ref<Inventory[]>([])
const members = ref<MemberWithName[]>([])

const showCreateModal = ref(false)

const {highlightId, reveal: revealEntry} = useQueryHighlight('entry')

/**
 * The orders, what may be ordered, and who they can be for.
 *
 * <p>An entry can name the person it is for, and an association orders for a station rather than for
 * anybody, so it neither offers the choice nor is allowed to ask who there is.
 */
const {loading, failure} = useAsyncLoader(async () => {
  const [e, inv, m] = await Promise.all([
    procurement.listProcurement(),
    inventory.listInventories(),
    routes.member ? stationMembers.listMembers().catch(() => []) : Promise.resolve([]),
  ])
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

const totals = computed(() => totalsOf(entries.value))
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
        <ProcurementList
          :entries="shownEntries"
          :can-manage-procurement="canManageProcurement"
          :highlight-id="highlightId"
          @fulfill="fulfillEntry"
          @ordered="setOrdered"
          @from-stock="openFromStock"
          @delete="deleteEntry"
        />
      </AsyncSection>

      <ProcurementStockModal
        v-if="stockEntry"
        v-model="showStockModal"
        :entry="stockEntry"
        @issued="reloadEntries"
      />

      <ProcurementCreateModal
        v-model="showCreateModal"
        :inventories="orderableInventories"
        :members="members"
        @created="onCreated"
      />
    </div>

    <ConfirmDeleteModal
      v-model="showDeleteEntry"
      :message="t('procurement.deleteConfirm')"
      @confirm="confirmDeleteEntry"
    />
  </ViewContent>
</template>
