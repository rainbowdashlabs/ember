/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, watch, type Ref} from 'vue'
import {
  InventoryType,
  StationModule,
  type InventoryArt,
  type InventoryContainer,
  type InventoryDetail,
  type InventoryItem,
  type LentOutItem,
  type MemberWithName,
  type MovementResponse,
} from '@/api/generated/schema'
import {inventory, inventoryArts, inventoryContainers, movements} from '@/api'
import {getLentOutByInventory} from '@/api/lending'
import {useSession} from '@/composables/useSession'
import {containerPathFor} from '@/util/containerPath'
import {piecesOnOpenMovements} from '@/util/movementPieces'
import {piecesHeldByLoans} from '@/util/loanHolds'
import {todayIsoDate} from '@/util/format'
import {memberDisplayName} from '@/views/stationview/members/listview/useMemberData'
import {useItemTable} from './useItemTable'
import {useItemSelection} from './useItemSelection'

/**
 * What an inventory's item list needs beside the pieces themselves, read and worked out once for any
 * page that shows the list: the kinds, the places with their paths, which pieces a loan or an open
 * movement holds, which pieces carry an id another piece also carries, the table with its kind, size
 * and holder columns, and the selection for batch changes.
 *
 * <p>Every extra read is optional: a module that is off, or a read that fails, leaves its part empty
 * and the list shows the pieces all the same.
 */
export function useItemListData(
    detail: Ref<InventoryDetail | null>,
    items: Ref<InventoryItem[]>,
    members: Ref<ReadonlyMap<number, MemberWithName>>,
) {
  const {isModuleEnabled} = useSession()
  const arts = ref<InventoryArt[]>([])
  const containers = ref<InventoryContainer[]>([])
  const lentOutItems = ref<LentOutItem[]>([])
  const openMovements = ref<MovementResponse[]>([])
  const duplicateIds = ref<ReadonlySet<number>>(new Set())

  const containerPathById = computed(() => {
    const byId = new Map<number, InventoryContainer>()
    for (const container of containers.value) byId.set(container.id, container)
    const paths = new Map<number, string>()
    for (const container of containers.value) paths.set(container.id, containerPathFor(byId, container.id))
    return paths
  })
  /** The pieces a loan holds, from its approval until its end date has passed, as the station is refused for them. */
  const lentItemStationMap = computed(() => piecesHeldByLoans(lentOutItems.value, todayIsoDate()))
  const movementItemMap = computed(() => piecesOnOpenMovements(openMovements.value))

  const selection = useItemSelection()
  watch(items, current => selection.keepOnly(current.map(item => item.id)))

  const itemTable = useItemTable({
    inventoryId: () => detail.value?.id ?? 0,
    items: () => items.value,
    sizes: () => detail.value?.sizes ?? [],
    hasSizes: () => detail.value?.hasSizes ?? false,
    isMixed: () => detail.value?.inventoryType === InventoryType.MIXED,
    sizeLabel: item => detail.value?.sizes?.find(size => size.id === item.sizeId)?.label ?? '',
    assignedName: item => {
      if (!item.assignedTo) return ''
      const member = members.value.get(item.assignedTo)
      return member ? memberDisplayName(member) : `#${item.assignedTo}`
    },
    artName: item => (item.artId ? arts.value.find(art => art.id === item.artId)?.name ?? '' : ''),
    hasDuplicateId: item => duplicateIds.value.has(item.id),
  })

  let latest = 0

  /**
   * Reads the kinds, places, loans and movements for the inventory now in `detail`. Of several reads
   * running at once only the latest is kept, so an older answer never lands over a newer one.
   */
  async function load() {
    const current = detail.value
    if (!current) return
    const inventoryId = current.id
    const homogeneous = current.homogeneous !== false
    const run = ++latest
    const [allContainers, allArts, lent, moving, twice] = await Promise.all([
      inventoryContainers.listContainers().catch(() => [] as InventoryContainer[]),
      homogeneous ? Promise.resolve([]) : inventoryArts.listArts(inventoryId).catch(() => [] as InventoryArt[]),
      isModuleEnabled(StationModule.INVENTORY_LENDING)
          ? getLentOutByInventory(inventoryId).catch(() => [] as LentOutItem[])
          : Promise.resolve([]),
      isModuleEnabled(StationModule.INVENTORY_MOVEMENTS)
          ? movements.listOpenMovements().catch(() => [] as MovementResponse[])
          : Promise.resolve([]),
      inventory.listDuplicateIdItems(inventoryId).catch(() => [] as number[]),
    ])
    if (run !== latest) return
    containers.value = allContainers
    arts.value = allArts
    lentOutItems.value = lent
    openMovements.value = moving
    duplicateIds.value = new Set(twice)
  }

  return {
    arts,
    containers,
    lentOutItems,
    containerPathById,
    lentItemStationMap,
    movementItemMap,
    selection,
    itemTable,
    load,
  }
}
