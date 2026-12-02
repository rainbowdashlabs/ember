/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {inventory, procurement, stationMembers} from '@/api'
import {
    StationModule,
    StationPermission,
    type Inventory,
    type InventoryItem,
    type MemberWithName,
    type ProcurementResponse,
    type ProcurementStage,
    type RequiredInventoryItem,
} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {gapOrderOf, replacementOf, stageOf as stageOfOrder, type ReplacementSeed} from './replacement'

/**
 * Ordering the replacement of a lost or damaged piece from a list of such pieces, or a piece a member is
 * owed: whether it may be ordered, how far an order for it has come, and the order window to open for it.
 *
 * <p>Only an inventory of identical pieces takes orders, and only whoever may order with the procurement
 * module on sees any of it.
 */
export function useReplacement() {
    const {t} = useI18n()
    const {hasPermission, isModuleEnabled} = useSession()
    const canProcure = computed(() => isModuleEnabled(StationModule.INVENTORY_PROCUREMENT)
        && hasPermission(StationPermission.INVENTORY_PROCUREMENT))

    const inventories = ref<Inventory[]>([])
    const members = ref<MemberWithName[]>([])
    const openOrders = ref<ProcurementResponse[]>([])
    const seed = ref<ReplacementSeed | null>(null)
    const showing = ref(false)

    const orderable = computed(() => new Set(inventories.value.filter(i => i.homogeneous).map(i => i.id)))

    /**
     * Reads what the order window needs and, where the rows do not bring it themselves, the orders already
     * replacing a piece.
     *
     * @param known  the station's inventories and members where the page has read them already
     * @param stages whether to read the open orders for {@link stageOf}
     */
    async function load(known?: {inventories: Inventory[]; members: MemberWithName[]}, stages = true) {
        if (!canProcure.value) return
        const [inv, mem, open] = await Promise.all([
            known?.inventories ?? inventory.listInventories(),
            known?.members ?? stationMembers.listMembers().catch(() => []),
            stages ? procurement.listOpen() : [],
        ])
        inventories.value = inv
        members.value = mem
        openOrders.value = open
    }

    function orderReplacing(itemId: number): ProcurementResponse | undefined {
        return openOrders.value.find(candidate => candidate.replaces?.id === itemId)
    }

    /** How far the open order replacing a piece has come, or null where none does. */
    function stageOf(itemId: number): ProcurementStage | null {
        const order = orderReplacing(itemId)
        return order ? stageOfOrder(order) : null
    }

    /** The open order replacing a piece, or null where none does. */
    function orderIdOf(itemId: number): number | null {
        return orderReplacing(itemId)?.id ?? null
    }

    /** Whether a replacement may be ordered for a piece here. */
    function offers(item: InventoryItem): boolean {
        return canProcure.value && orderable.value.has(item.inventoryId)
    }

    /** Opens the order window for the replacement of a piece. */
    function start(item: InventoryItem) {
        seed.value = replacementOf(item, piece => t('procurement.replacementNote', {piece}))
        showing.value = true
    }

    /** The open orders filling a member's gaps: placed for them and replacing nothing. */
    function ordersFilling(memberId: number): ProcurementResponse[] {
        return openOrders.value.filter(order => order.memberId === memberId
            && order.replaces == null
            && order.fulfilledAt == null)
    }

    /** Opens the order window for a piece a member is owed and nobody holds for them. */
    function startGap(requirement: RequiredInventoryItem, memberId: number) {
        seed.value = gapOrderOf(requirement, memberId)
        showing.value = true
    }

    return {canProcure, inventories, members, seed, showing, load, stageOf, orderIdOf, offers, start, ordersFilling, startGap}
}
