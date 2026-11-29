/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {InventoryType, StationModule, StationPermission} from '@/api/generated/schema'
import type {
  InventoryArt,
  InventoryContainer,
  InventoryDetail,
  InventoryItem,
  InventorySize,
  LentOutItem,
  MemberWithName,
  MovementResponse,
  ProcurementResponse,
} from '@/api/generated/schema'
import { inventory, inventoryArts, inventoryContainers, inventoryPictures, movements, stationMembers, procurement } from '@/api'
import { piecesOnOpenMovements } from '@/util/movementPieces'
import { piecesHeldByLoans } from '@/util/loanHolds'
import { todayIsoDate } from '@/util/format'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { getLentOutByInventory } from '@/api/lending'
import { useStations } from '@/composables/useStations'
import { containerPathFor } from '@/util/containerPath'
import DetailHeader from './detailview/DetailHeader.vue'
import DetailLoadedContent from './detailview/DetailLoadedContent.vue'
import DetailViewModals from './detailview/DetailViewModals.vue'
import { useItemTable } from './itemtable/useItemTable'
import { useItemSelection } from './itemtable/useItemSelection'
import { memberDisplayName } from '@/views/stationview/members/listview/useMemberData'

const routes = useInventoryRoutes()

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { currentStationId } = useStations()
const { hasPermission, isModuleEnabled } = useSession()

const inventoryId = computed(() => Number(route.params.id))
const detail = ref<InventoryDetail | null>(null)
const items = ref<InventoryItem[]>([])
/**
 * The kinds of a drawer of different things. Most drawers have none, so an empty list is the
 * ordinary answer and leaves the flat list exactly as it was.
 */
const arts = ref<InventoryArt[]>([])
const memberMap = ref<Map<number, MemberWithName>>(new Map())
const openProcurement = ref<ProcurementResponse[]>([])
const lentOutItems = ref<LentOutItem[]>([])
const openMovements = ref<MovementResponse[]>([])

/** Which movement carries each piece that one carries, setting out or promised. */
const movementItemMap = computed(() => piecesOnOpenMovements(openMovements.value))
const containers = ref<InventoryContainer[]>([])
const modals = ref<InstanceType<typeof DetailViewModals> | null>(null)

const containerPathById = computed(() => {
  const byId = new Map<number, InventoryContainer>()
  for (const c of containers.value) byId.set(c.id, c)
  const out = new Map<number, string>()
  for (const c of containers.value) out.set(c.id, containerPathFor(byId, c.id))
  return out
})

function itemSizeLabel(item: InventoryItem): string {
  if (!item.sizeId || !detail.value?.sizes) return ''
  return detail.value.sizes.find(s => s.id === item.sizeId)?.label ?? ''
}

function itemAssignedName(item: InventoryItem): string {
  if (!item.assignedTo) return ''
  const member = memberMap.value.get(item.assignedTo)
  return member ? memberDisplayName(member) : `#${item.assignedTo}`
}

function itemArtName(item: InventoryItem): string {
  if (!item.artId) return ''
  return arts.value.find(art => art.id === item.artId)?.name ?? ''
}

/** The pieces ticked for a change to all of them, kept across a reload and pruned to what is left. */
const selection = useItemSelection()
watch(items, current => selection.keepOnly(current.map(item => item.id)))

const itemTable = useItemTable({
  inventoryId: () => inventoryId.value,
  items: () => items.value,
  sizes: () => detail.value?.sizes ?? [],
  hasSizes: () => detail.value?.hasSizes ?? false,
  isMixed: () => detail.value?.inventoryType === InventoryType.MIXED,
  sizeLabel: itemSizeLabel,
  assignedName: itemAssignedName,
  artName: itemArtName,
})

/**
 * The inventory's own name at the head of the page, because "Inventar-Details" shows nothing about
 * which one is open: it is the same word above every stock screen, and it is what the tab, the
 * history and a bookmark all end up carrying. The word stands until the inventory has arrived, and
 * where it could not be fetched at all.
 */
const pageTitle = computed(() => detail.value?.name || t('pages.inventory-detail.title'))

/** The inventory's photo for the head of the page, where it has one. */
const inventoryPictureSrc = computed(() => detail.value?.pictureKey
    ? inventoryPictures.inventoryPictureUrl(detail.value.id, detail.value.pictureKey, 256)
    : null)

const canEdit = computed(() => hasPermission(StationPermission.INVENTORY_EDIT))
const canProcure = computed(() =>
    isModuleEnabled(StationModule.INVENTORY_PROCUREMENT) && hasPermission(StationPermission.INVENTORY_PROCUREMENT))
const canCreateInternal = computed(() => hasPermission(StationPermission.INVENTORY_CREATE_INTERNAL))
const canCreateExternal = computed(() => hasPermission(StationPermission.INVENTORY_CREATE_EXTERNAL))

/**
 * What this screen offers. Ordering more needs something to be more of, which a drawer of different
 * things has not got, so procurement is not offered there.
 */
const permissions = computed(() => {
  const type = detail.value?.inventoryType ?? InventoryType.INTERNAL
  const canCreateItem = type === InventoryType.INTERNAL ? canCreateInternal.value
    : type === InventoryType.EXTERNAL ? canCreateExternal.value
    : canCreateInternal.value || canCreateExternal.value
  return {
    canEdit: canEdit.value,
    canProcure: canProcure.value && (detail.value?.homogeneous ?? true),
    canCreateItem,
    canQuickAssign: (type === InventoryType.EXTERNAL || type === InventoryType.MIXED) && canCreateExternal.value,
    canAddInternal: type !== InventoryType.EXTERNAL && canCreateInternal.value,
    canTakeStock: routes.intake !== undefined,
  }
})

/** Writing the whole inventory down at once is a screen of its own rather than a dialog. */
function openIntake() {
  if (routes.intake) router.push({name: routes.intake, params: {id: inventoryId.value}})
}

/**
 * What the stock screen does when something is asked of a piece.
 *
 * <p>Every one of them opens a dialog, and the dialogs live in one component, so they are handed
 * over as a set rather than written out one line per action.
 */
const actions = computed(() => ({
  fulfillProcurement: (id: number) => modals.value?.fulfillProcurement(id),
  openProcurementModal: () => modals.value?.openProcurement(),
  openQuickAssign: () => modals.value?.openQuickAssign(),
  openAdd: () => modals.value?.openAdd(),
  openIntake,
  assign: (item: InventoryItem) => modals.value?.openAssign(item.id),
  unassign: (item: InventoryItem) => modals.value?.unassign(item),
  edit: (item: InventoryItem) => modals.value?.openEdit(item),
  markLost: (item: InventoryItem) => modals.value?.markLost(item),
  markFound: (item: InventoryItem) => modals.value?.markFound(item),
  history: (item: InventoryItem) => modals.value?.openHistory(item),
  delete: (item: InventoryItem) => modals.value?.openDelete(item),
  assignFree: (itemId: number) => modals.value?.openAssign(itemId),
}))

/** The pieces a loan holds, from its approval until its end date has passed, as the station is refused for them. */
const lentItemStationMap = computed(() => piecesHeldByLoans(lentOutItems.value, todayIsoDate()))

function isLentOut(itemId: number): boolean {
  return lentItemStationMap.value.has(itemId)
}

const lostItems = computed(() => items.value.filter(i => i.lostAt))

/**
 * The headline figures of the inventory. A damaged piece on the shelf is neither handed out nor free, so it
 * stands in none of the four and the figures may add up to less than the total; the damaged pieces have a
 * page of their own.
 */
const counts = computed(() => ({
  total: items.value.length,
  lost: lostItems.value.length,
  lentOut: lentItemStationMap.value.size,
  assigned: items.value.filter(i => i.assignedTo && !i.lostAt && !isLentOut(i.id)).length,
  free: items.value.filter(i => !i.assignedTo && !i.lostAt && !i.defectAt && !isLentOut(i.id)).length,
}))

const freeItems = computed(() => items.value.filter(i => !i.assignedTo && !i.lostAt && !i.defectAt && !isLentOut(i.id)))
const unassignedMembers = computed(() => [...memberMap.value.values()])

const sizeDistribution = computed(() => {
  if (!detail.value?.hasSizes || !detail.value.sizes) return []
  return detail.value.sizes.map(size => {
    const sizeItems = items.value.filter(i => i.sizeId === size.id)
    return {
      size,
      total: sizeItems.length,
      assigned: sizeItems.filter(i => i.assignedTo && !i.lostAt && !isLentOut(i.id)).length,
      free: sizeItems.filter(i => !i.assignedTo && !i.lostAt && !i.defectAt && !isLentOut(i.id)).length,
      lost: sizeItems.filter(i => i.lostAt).length,
      lent: sizeItems.filter(i => isLentOut(i.id)).length,
    }
  })
})

const noSizeItems = computed(() => {
  if (!detail.value?.hasSizes) return []
  const nosizeItems = items.value.filter(i => !i.sizeId)
  if (nosizeItems.length === 0) return []
  return [{
    size: null as InventorySize | null,
    total: nosizeItems.length,
    assigned: nosizeItems.filter(i => i.assignedTo && !i.lostAt && !isLentOut(i.id)).length,
    free: nosizeItems.filter(i => !i.assignedTo && !i.lostAt && !i.defectAt && !isLentOut(i.id)).length,
    lost: nosizeItems.filter(i => i.lostAt).length,
    lent: nosizeItems.filter(i => isLentOut(i.id)).length,
  }]
})

const allSizeStats = computed(() => [...sizeDistribution.value, ...noSizeItems.value])

const {loading, failure, reload: loadData} = useAsyncLoader(async () => {
  const [inv, allItems, members, allContainers] = await Promise.all([
    inventory.getInventory(inventoryId.value),
    inventory.listItems(inventoryId.value),
    currentStationId.value ? stationMembers.listMembers() : Promise.resolve([]),
    inventoryContainers.listContainers().catch(() => [] as InventoryContainer[]),
  ])
  detail.value = inv
  items.value = allItems
  containers.value = allContainers
  arts.value = inv.homogeneous === false
      ? await inventoryArts.listArts(inventoryId.value).catch(() => [] as InventoryArt[])
      : []
  const map = new Map<number, MemberWithName>()
  for (const m of members) map.set(m.id, m)
  memberMap.value = map
  openProcurement.value = []
  if (isModuleEnabled(StationModule.INVENTORY_PROCUREMENT)) {
    try {
      const allProc = await procurement.listOpen()
      openProcurement.value = allProc.filter(p => p.inventoryId === inventoryId.value)
    } catch { openProcurement.value = [] }
  }
  lentOutItems.value = []
  if (isModuleEnabled(StationModule.INVENTORY_LENDING)) {
    try {
      lentOutItems.value = await getLentOutByInventory(inventoryId.value)
    } catch { lentOutItems.value = [] }
  }
  openMovements.value = await loadMovements()
})

/**
 * The station's running movements, read for the pieces they carry. A failure leaves the pieces without their
 * badge rather than the page without its stock, since the movement still refuses a second use of one.
 */
async function loadMovements(): Promise<MovementResponse[]> {
  if (!isModuleEnabled(StationModule.INVENTORY_MOVEMENTS)) return []
  try {
    return await movements.listOpenMovements()
  } catch {
    return []
  }
}

function goBack() { router.push({ name: routes.manage }) }

/** The way into the settings, the sizes and the kinds of this same inventory. */
function goEdit() { router.push({ name: routes.edit, params: { id: inventoryId.value } }) }
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.inventory-detail.subtitle')"
  >
    <div class="space-y-6">
      <DetailHeader
        :name="detail?.name ?? ''"
        :inventory-type="detail?.inventoryType ?? null"
        :has-sizes="detail?.hasSizes ?? false"
        :homogeneous="detail?.homogeneous ?? true"
        :art-count="detail?.homogeneous === false ? arts.length : null"
        :can-edit="permissions.canEdit"
        :picture-src="inventoryPictureSrc"
        @back="goBack"
        @edit="goEdit"
      />

      <Spinner v-if="loading && !detail" size="lg" />
      <FailureAlert :failure="failure"/>

      <DetailLoadedContent
        v-if="detail"
        :detail="detail"
        :items="items"
        :arts="arts"
        :free-items="freeItems"
        :lost-items="lostItems"
        :member-map="memberMap"
        :open-procurement="openProcurement"
        :lent-out-items="lentOutItems"
        :lent-item-station-map="lentItemStationMap"
        :movement-item-map="movementItemMap"
        :container-path-by-id="containerPathById"
        :counts="counts"
        :all-size-stats="allSizeStats"
        :permissions="permissions"
        :item-table="itemTable"
        :selection="selection"
        v-on="actions"
        @batch-changed="loadData"
      />

      <DetailViewModals
        ref="modals"
        :detail="detail"
        :member-map="memberMap"
        :unassigned-members="unassignedMembers"
        @reload="loadData"
        @error="failure = $event"
      />
    </div>
  </ViewContent>
</template>
