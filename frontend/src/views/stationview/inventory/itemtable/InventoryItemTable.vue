/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import SizeBadge from '@/components/badge/SizeBadge.vue'
import MemberInventoryLink from '@/components/inventory/MemberInventoryLink.vue'
import MovementPieceBadge from '@/components/inventory/MovementPieceBadge.vue'
import RecordTable from '@/components/table/RecordTable.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import {computed} from 'vue'
import {ItemOwner, type InventoryItem} from '@/api/generated/schema'
import type {PersonIdentity} from '@/util/personIdentity'
import {formatDate} from '@/util/format'
import ItemActions from '../itemstable/ItemActions.vue'
import type {InventoryItemActionEmits} from '../itemEmits'
import type {ItemTableApi} from './useItemTable'
import type {ItemSelection} from './useItemSelection'

/**
 * The pieces of one inventory, in the table every screen of the inventory shows them in.
 *
 * <p>The piece's name leads to its own page and the holder's name to what else they hold. A piece
 * that is lost is dimmed and shows since when; one lent to another station shows to whom, and one an
 * open movement carries shows which movement and leads to it.
 *
 * <p>While a selection is active every row carries a box, and the box in the head ticks every row
 * this part of the table shows, after search and filters.
 */
const props = withDefaults(defineProps<{
  items: ItemTableApi
  /** The pieces of this part, where the inventory is shown a block per kind. */
  subset?: readonly InventoryItem[]
  showActions?: boolean
  lentItemMap?: ReadonlyMap<number, string>
  /** The movement carrying each piece an open movement carries, promised or on its way. */
  movementItemMap?: ReadonlyMap<number, number>
  containerPathById?: Map<number, string>
  memberIdentity: (memberId: number) => PersonIdentity | null | undefined
  /** The pieces ticked for a change to all of them, when this screen offers that. */
  selection?: ItemSelection
}>(), {
  subset: undefined,
  selection: undefined,
  showActions: false,
  lentItemMap: () => new Map(),
  movementItemMap: () => new Map(),
  containerPathById: () => new Map(),
})

const emit = defineEmits<InventoryItemActionEmits>()

const {t} = useI18n()
const routes = useInventoryRoutes()

function locationOf(item: InventoryItem): string {
  return item.containerId ? props.containerPathById.get(item.containerId) ?? '' : ''
}

const shownIds = computed(() => (props.subset ?? props.items.table.rows).map(row => row.id))

const selecting = computed(() => props.selection?.active.value === true)

function dimmedWhenLost(item: InventoryItem): string {
  return item.lostAt ? 'opacity-60' : ''
}
</script>

<template>
  <RecordTable
      :row-class="dimmedWhenLost"
      :subset="subset"
      :table="items.table"
      menu-actions
      plain
      test-id="items-table"
  >
    <template v-if="selecting" #lead-head>
      <CheckboxInput
          :aria-label="t('inventory.batch.selectAll')"
          :indeterminate="selection?.someOf(shownIds)"
          :model-value="selection?.allOf(shownIds)"
          data-testid="items-select-all"
          @update:model-value="selection?.toggleAll(shownIds)"
      />
    </template>
    <template v-if="selecting" #lead="{row}">
      <CheckboxInput
          :aria-label="t('inventory.batch.selectOne', {name: row.name})"
          :model-value="selection?.has(row.id)"
          data-testid="item-select"
          @update:model-value="selection?.toggle(row.id)"
      />
    </template>
    <template #cell-name="{row}">
      <router-link :to="{name: routes.item, params: {id: row.id}}" class="font-medium hover:text-primary hover:underline">{{ row.name }}</router-link>
      <span v-if="row.lostAt" class="ml-2 text-xs text-error font-normal">{{ t('inventory.edit.lost') }} ({{ formatDate(row.lostAt) }})</span>
      <ErrorBadge v-else-if="row.defectAt" class="ml-2" data-testid="item-damaged-badge">{{ t('itemDefect.badge') }}</ErrorBadge>
      <InfoBadge v-if="lentItemMap.has(row.id)" class="ml-2">
        <font-awesome-icon :icon="['fas', 'arrow-right-arrow-left']" class="mr-0.5 h-2.5 w-2.5"/>
        {{ t('inventory.detail.lentTo') }} {{ lentItemMap.get(row.id) }}
      </InfoBadge>
      <MovementPieceBadge :movement-id="movementItemMap.get(row.id)" class="ml-2"/>
    </template>
    <template #cell-internalId="{row, text}">
      <span>{{ text }}</span>
      <ErrorBadge v-if="items.hasDuplicateId(row)" class="ml-2" :data-testid="`item-duplicate-id-${row.id}`"
                  :title="t('inventory.ids.duplicateHint')">{{ t('inventory.ids.duplicate') }}</ErrorBadge>
    </template>
    <template #cell-size="{row, text}">
      <SizeBadge v-if="text" :lost="!!row.lostAt">{{ text }}</SizeBadge>
    </template>
    <template #cell-owner="{row}">
      <PrimaryBadge v-if="row.ownerKind === ItemOwner.STATION">{{ t('inventory.edit.ownerStation') }}</PrimaryBadge>
      <SecondaryBadge v-else-if="row.ownerKind === ItemOwner.CLUSTER">{{ t('inventory.edit.ownerCluster') }}</SecondaryBadge>
      <InfoBadge v-else-if="row.ownerKind === ItemOwner.PARTNER_STATION">{{ t('inventory.edit.ownerPartner') }}</InfoBadge>
    </template>
    <template #cell-tags="{row}">
      <span class="flex flex-wrap gap-1">
        <SecondaryBadge v-for="name in items.itemTagNames(row)" :key="name">{{ name }}</SecondaryBadge>
      </span>
    </template>
    <template #cell-assigned="{row}">
      <MemberInventoryLink v-if="row.assignedTo" :identity="memberIdentity(row.assignedTo)" :member-id="row.assignedTo"/>
      <router-link v-else-if="locationOf(row) && row.containerId"
                :to="{name: routes.container, params: {id: String(row.containerId)}}"
                :data-testid="`item-place-${row.id}`"
                class="inline-flex items-center gap-1 text-(--text-muted) hover:underline">
        <font-awesome-icon :icon="['fas', 'box']" class="h-3 w-3"/>
        {{ locationOf(row) }}
      </router-link>
    </template>
    <template #actions="{row}">
      <ItemActions
          :item="row"
          :lent-out="lentItemMap.has(row.id)"
          :on-movement="movementItemMap.has(row.id)"
          :show-actions="showActions"
          @assign="emit('assign', $event)"
          @delete="emit('delete', $event)"
          @edit="emit('edit', $event)"
          @history="emit('history', $event)"
          @mark-found="emit('markFound', $event)"
          @mark-lost="emit('markLost', $event)"
          @unassign="emit('unassign', $event)"
      />
    </template>
  </RecordTable>
</template>
