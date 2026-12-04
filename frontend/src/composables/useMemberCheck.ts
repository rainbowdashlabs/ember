/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, ref, type Ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type {
    CheckResult,
    CorrectItemRequest,
    InventoryItem,
    MemberCheckState,
    MovementStanding,
    RequiredInventoryItem,
} from '@/api/generated/schema'
import { inventoryCheck, movements, procurement } from '@/api'
import type { HandOutMode } from '@/components/inventory/HandOutChoice.vue'
import { showToast } from '@/util/toast'
import { describeFailure, type Failure } from '@/util/failure'

/**
 * One thing still to be looked at during a check: either an item the member holds, or an empty
 * slot for an item they should hold but do not.
 *
 * <p>`position` and `total` show which of the requirement's pieces this is: the first of two shirts
 * reads 1/2. Where a requirement is about a single piece, `total` is one and there is nothing to
 * count off.
 */
export type CheckEntry =
  | { type: 'item'; item: InventoryItem; req: RequiredInventoryItem; position: number; total: number }
  | { type: 'slot'; req: RequiredInventoryItem; slotIndex: number; position: number; total: number }

/**
 * The working state of one member's inventory check: what has been marked, what is missing, and
 * every operation that changes an assignment while the check is open.
 *
 * The check is edited entirely in the browser and only persisted when it is completed, so the
 * marks live here rather than on the server. Each map is replaced rather than mutated so Vue sees
 * the change.
 *
 * @param memberId the member being checked
 * @param state    the server-side check state, replaced by every assignment operation
 * @param failure  the view's failure channel, described so the walker sees what to do about it
 */
export function useMemberCheck(
  memberId: Ref<number>,
  state: Ref<MemberCheckState | null>,
  failure: Ref<Failure | null>,
) {
  const { t } = useI18n()

  const itemResults = ref<Map<number, CheckResult>>(new Map())
  const itemNotes = ref<Map<number, string>>(new Map())

  /** Whether what the check hands out goes over the counter now or is written down as promised. */
  const handOutMode = ref<HandOutMode>('NOW')

  /** The slots already ordered for, as `inventory-slot`, so the offer is not made twice. */
  const slotProcurements = ref<Set<string>>(new Set())
  const slotSelections = ref<Map<string, string>>(new Map())
  const slotsNotInPossession = ref<Set<string>>(new Set())

  /**
   * Runs an assignment operation, replacing the check state with its result and reporting a
   * failure through the view's error channel rather than throwing.
   */
  async function apply(operation: () => Promise<MemberCheckState>, onSuccess?: () => void) {
    failure.value = null
    try {
      state.value = await operation()
      onSuccess?.()
    } catch (e) {
      failure.value = describeFailure(e, t)
    }
  }

  function takeSelection(key: string): string | undefined {
    const selected = slotSelections.value.get(key)
    slotSelections.value.delete(key)
    slotSelections.value = new Map(slotSelections.value)
    return selected
  }

  function forgetResult(itemId: number) {
    itemResults.value.delete(itemId)
    itemResults.value = new Map(itemResults.value)
  }

  function setResult(itemId: number, result: CheckResult) {
    if (itemResults.value.get(itemId) === result) {
      itemResults.value.delete(itemId)
    } else {
      itemResults.value.set(itemId, result)
    }
    itemResults.value = new Map(itemResults.value)
  }

  function setNote(itemId: number, note: string) {
    itemNotes.value.set(itemId, note)
    itemNotes.value = new Map(itemNotes.value)
  }

  function updateSelection(key: string, value: string) {
    slotSelections.value.set(key, value)
    slotSelections.value = new Map(slotSelections.value)
  }

  function assignedForInventory(inventoryId: number): InventoryItem[] {
    return state.value?.assigned.filter(i => i.inventoryId === inventoryId) ?? []
  }

  function availableForInventory(inventoryId: number): InventoryItem[] {
    return state.value?.unassigned[inventoryId] ?? []
  }

  function emptySlotCount(req: RequiredInventoryItem): number {
    return Math.max(0, req.requiredQuantity - req.assignedQuantity)
  }

  function toggleNotInPossession(inventoryId: number, slotIdx: number) {
    const key = `${inventoryId}-${slotIdx}`
    const next = new Set(slotsNotInPossession.value)
    if (next.has(key)) next.delete(key)
    else next.add(key)
    slotsNotInPossession.value = next
  }

  const allMarked = computed(() => {
    if (!state.value) return false
    const assignedMarked = state.value.assigned.every(item => itemResults.value.has(item.id))
    const emptyMarked = state.value.required.every(req => {
      for (let i = 1; i <= emptySlotCount(req); i++) {
        if (!slotsNotInPossession.value.has(`${req.inventoryId}-${i}`)) return false
      }
      return true
    })
    return assignedMarked && emptyMarked
  })

  /** Whether anything at all has been marked, which is what makes a half walked check worth saving. */
  const anyMarked = computed(() => itemResults.value.size > 0 || slotsNotInPossession.value.size > 0)

  const uncheckedEntries = computed((): CheckEntry[] => {
    if (!state.value) return []
    const entries: CheckEntry[] = []
    for (const req of state.value.required) {
      const items = assignedForInventory(req.inventoryId)
      const total = items.length + emptySlotCount(req)
      items.forEach((item, index) => {
        if (!itemResults.value.has(item.id)) {
          entries.push({ type: 'item', item, req, position: index + 1, total })
        }
      })
      for (let i = 1; i <= emptySlotCount(req); i++) {
        if (!slotsNotInPossession.value.has(`${req.inventoryId}-${i}`)) {
          entries.push({ type: 'slot', req, slotIndex: i, position: items.length + i, total })
        }
      }
    }
    return entries
  })

  function markAllConfirmed() {
    if (!state.value) return
    for (const item of state.value.assigned) {
      if (!itemResults.value.has(item.id)) itemResults.value.set(item.id, 'CONFIRMED')
    }
    itemResults.value = new Map(itemResults.value)
  }

  /**
   * Hands a piece to the member, or writes down that they are to get it.
   *
   * <p>A planned hand-out leaves the piece where it is, so the check's own state has to be read again
   * rather than taken from the assignment's answer: nothing was assigned.
   */
  async function assignItem(itemId: number, inventoryId?: number | null) {
    if (handOutMode.value === 'PLANNED') {
      await apply(async () => {
        await movements.planHandOut(memberId.value, itemId, inventoryId ?? null)
        return inventoryCheck.startCheck(memberId.value)
      })
      return
    }
    await apply(() => inventoryCheck.assignItem(memberId.value, itemId))
  }

  async function createAndAssign(inventoryId: number, sizeId: number | null) {
    await apply(() => inventoryCheck.createAndAssign(memberId.value, inventoryId, sizeId))
  }

  async function assignToSlot(inventoryId: number, slotIndex: number) {
    const key = `${inventoryId}-${slotIndex}`
    const selected = slotSelections.value.get(key)
    if (!selected) return
    if (handOutMode.value === 'PLANNED') {
      await apply(async () => {
        await movements.planHandOut(memberId.value, Number(selected), inventoryId)
        return inventoryCheck.startCheck(memberId.value)
      }, () => takeSelection(key))
      return
    }
    await apply(() => inventoryCheck.assignItem(memberId.value, Number(selected)), () => takeSelection(key))
  }

  /**
   * Writes down what the member is really holding, in place of what the record shows.
   *
   * <p>The mark on the piece coming off the record goes with it: it was a mark about something the
   * member never had, and leaving it behind would count a piece nobody is looking at any more.
   */
  async function correctItem(payload: CorrectItemRequest) {
    if (payload.oldItemId) forgetResult(payload.oldItemId)
    await apply(() => inventoryCheck.correctItem(memberId.value, payload))
  }

  async function createAndAssignToSlot(req: RequiredInventoryItem, slotIndex: number) {
    const key = `create-${req.inventoryId}-${slotIndex}`
    const sizeId = slotSelections.value.get(key)
    await apply(
      () => inventoryCheck.createAndAssign(memberId.value, req.inventoryId, sizeId ? Number(sizeId) : null),
      () => takeSelection(key),
    )
  }

  /** Takes a piece back from the member, answering what was asked about the box it remembers. */
  async function unassignItem(itemId: number, backToLastBox: boolean | null = null) {
    forgetResult(itemId)
    itemNotes.value.delete(itemId)
    itemNotes.value = new Map(itemNotes.value)
    await apply(() => inventoryCheck.unassignItem(memberId.value, itemId, backToLastBox))
  }

  /**
   * Orders the piece that would fill an empty slot, and settles the slot with it.
   *
   * <p>Raised where the store holds nothing that fits, which is what a procurement is for. Nothing
   * has been lost here: the member is simply owed something that is not there.
   *
   * <p>The slot is marked as one they do not have, because that is what it is and what the order has
   * just confirmed. Without it the walk would offer the same empty slot again, with the order already
   * placed behind it.
   */
  async function createProcurementForSlot(req: RequiredInventoryItem, slotIndex: number, sizeId?: number) {
    failure.value = null
    try {
      await procurement.createProcurement({
        inventoryId: req.inventoryId,
        memberId: memberId.value,
        sizeId,
      })
      const key = `${req.inventoryId}-${slotIndex}`
      slotProcurements.value = new Set([...slotProcurements.value, key])
      if (!slotsNotInPossession.value.has(key)) {
        slotsNotInPossession.value = new Set([...slotsNotInPossession.value, key])
      }
      showToast(t('inventory.check.procurementNoted'), 'success')
    } catch (e) {
      failure.value = describeFailure(e, t)
    }
  }

  function sizeLabel(req: RequiredInventoryItem, sizeId?: number | null): string {
    if (!sizeId || !req.sizes.length) return ''
    return req.sizes.find(s => s.id === sizeId)?.label ?? ''
  }

  /**
   * Where the movement already running on a piece stands, and null when nothing runs on it. A piece
   * can only be on one movement at a time, so this is what decides whether a swap is worth offering
   * for it. It is the movement's own standing, the last step that happened and whose turn it is, so
   * the walk shows what the movement list shows and never names the step still being waited on.
   */
  function movementOf(itemId: number): MovementStanding | null {
    return state.value?.onTheMove?.[itemId] ?? null
  }

  function itemLabel(item: InventoryItem, req: RequiredInventoryItem): string {
    const parts = [item.name]
    if (item.internalId) parts.push(`(${item.internalId})`)
    const size = sizeLabel(req, item.sizeId)
    if (size) parts.push(size)
    return parts.join(' ')
  }

  /**
   * Drops every mark so the next member starts from a clean check.
   */
  function reset() {
    itemResults.value = new Map()
    itemNotes.value = new Map()
    slotSelections.value = new Map()
    slotsNotInPossession.value = new Set()
    handOutMode.value = 'NOW'
  }

  return {
    itemResults,
    itemNotes,
    slotSelections,
    slotsNotInPossession,
    allMarked,
    anyMarked,
    uncheckedEntries,
    setResult,
    forgetResult,
    setNote,
    updateSelection,
    assignedForInventory,
    availableForInventory,
    emptySlotCount,
    toggleNotInPossession,
    markAllConfirmed,
    handOutMode,
    assignItem,
    createAndAssign,
    assignToSlot,
    correctItem,
    createAndAssignToSlot,
    unassignItem,
    createProcurementForSlot,
    slotProcurements,
    sizeLabel,
    itemLabel,
    movementOf,
    reset,
  }
}
