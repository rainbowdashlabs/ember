/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import RecordTable from '@/components/table/RecordTable.vue'
import {ColumnTypes, type TableColumn} from '@/components/table/tableColumn'
import {inventory} from '@/api'
import type {DamagedPiece} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useDataTable} from '@/composables/useDataTable'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {useRouter} from 'vue-router'
import ProcurementCreateModal from './procurementview/ProcurementCreateModal.vue'
import ReplacementAction from './procurementview/ReplacementAction.vue'
import {useReplacement} from './procurementview/useReplacement'

/**
 * Every damaged piece of the station in one list, the longest damaged first: what it is, out of which
 * inventory, who holds it, what is broken and since when. A row leads to the piece, where it is marked
 * repaired or beyond repair. Where the station orders gear, a replacement can be ordered from the row,
 * and the row then shows how far that order has come and leads to it, or to the movement already bringing
 * one.
 */
const {t} = useI18n()
const routes = useInventoryRoutes()
const router = useRouter()
const pieces = ref<DamagedPiece[]>([])

const replacement = useReplacement()

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const [answer] = await Promise.all([inventory.listDamaged(), replacement.load(undefined, false)])
  if (isCurrent()) pieces.value = answer
})

const columns = computed<TableColumn<DamagedPiece>[]>(() => [
  {key: 'item', label: t('inventoryDamaged.colItem'), type: ColumnTypes.TEXT, value: piece => piece.item.name},
  {key: 'inventory', label: t('inventoryDamaged.colInventory'), type: ColumnTypes.TEXT, value: piece => piece.inventoryName},
  {key: 'holder', label: t('inventoryDamaged.colHolder'), type: ColumnTypes.TEXT, value: piece => piece.holderName ?? ''},
  {key: 'note', label: t('inventoryDamaged.colNote'), type: ColumnTypes.TEXT, value: piece => piece.item.defectNote ?? ''},
  {key: 'since', label: t('inventoryDamaged.colSince'), type: ColumnTypes.DATE, value: piece => piece.item.defectAt},
  {key: 'markedBy', label: t('inventoryDamaged.colMarkedBy'), type: ColumnTypes.TEXT, value: piece => piece.markedByName ?? ''},
])

const table = useDataTable<DamagedPiece>({
  id: 'inventory-damaged',
  rows: () => pieces.value,
  columns,
  rowKey: piece => piece.item.id,
  searchText: piece => piece.item.internalId ?? '',
})

function itemHref(piece: DamagedPiece): string {
  return routes.item ? router.resolve({name: routes.item, params: {id: piece.item.id}}).href : ''
}
</script>

<template>
  <ViewContent :title="t('pages.inventory-damaged.title')" :subtitle="t('pages.inventory-damaged.subtitle')">
    <AsyncSection :failure="failure" :loading="loading" :empty="pieces.length === 0" :empty-message="t('inventoryDamaged.empty')">
      <RecordTable :table="table" test-id="inventory-damaged">
        <template #cell-item="{row, text}">
          <AppLink v-if="itemHref(row)" :href="itemHref(row)" class="font-medium">{{ text || row.item.internalId }}</AppLink>
          <span v-else class="font-medium">{{ text || row.item.internalId }}</span>
          <MutedText v-if="row.item.internalId" tag="div">{{ row.item.internalId }}</MutedText>
        </template>
        <template v-if="replacement.canProcure.value" #actions="{row}">
          <ReplacementAction :stage="row.replacement ?? null" :order-id="row.replacementId ?? null"
                             :offered="replacement.offers(row.item)" :movement-id="row.movementId ?? null" @procure="replacement.start(row.item)"/>
        </template>
      </RecordTable>
    </AsyncSection>
    <ProcurementCreateModal v-if="replacement.canProcure.value" v-model="replacement.showing.value"
                            :inventories="replacement.inventories.value" :members="replacement.members.value"
                            :replacing="replacement.seed.value" :member-optional="replacement.seed.value?.memberId == null"
                            @created="reload"/>
  </ViewContent>
</template>
