/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {InventoryAttachmentLevel, type InventoryAttachment} from '@/api/generated/schema'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import AttachmentsPanel from '@/components/attachments/AttachmentsPanel.vue'
import InventoryDocumentsCard from '@/components/inventory/InventoryDocumentsCard.vue'
import ItemDocumentsPanel from './ItemDocumentsPanel.vue'

const listDocuments = vi.hoisted(() => vi.fn())
vi.mock('@/api/inventoryDocuments', async original => ({
    ...(await original<typeof import('@/api/inventoryDocuments')>()),
    listDocuments,
}))

function document(id: number, level: InventoryAttachmentLevel): InventoryAttachment {
    return {
        id, level, ownerId: 1, fileId: 40, label: null, internal: false, sharedInLending: false, sharedPublicly: false, sortOrder: 0,
        createdAt: '2026-12-07T10:00:00Z', fileName: `doc-${id}.pdf`, mimeType: 'application/pdf', fileSize: 8, contentHash: 'h',
    }
}

function panel(editable: boolean) {
    return mountSuspended(ItemDocumentsPanel, {
        props: {itemId: 7, editable},
        global: {stubs: {AttachmentsPanel: true, InventoryDocumentsCard: true}},
    })
}

/** Whoever edits the piece writes its own documents and reads the rest below; everybody else reads all of them. */
describe('ItemDocumentsPanel', () => {
    it('lets an editor write the piece\'s own documents at its address and lists the kind\'s and inventory\'s below', async () => {
        const wrapper = await panel(true)

        expect(wrapper.getComponent(InventoryDocumentsCard).props('at')).toBe('/inventory-items/7/attachments')
        expect(wrapper.findAllComponents(AttachmentsPanel)).toHaveLength(1)
    })

    it('shows everybody else one list of everything the piece shows', async () => {
        const wrapper = await panel(false)

        expect(wrapper.findComponent(InventoryDocumentsCard).exists()).toBe(false)
        expect(wrapper.findAllComponents(AttachmentsPanel)).toHaveLength(1)
    })

    it('writes only the piece\'s own documents in its card, never its kind\'s or its inventory\'s', async () => {
        listDocuments.mockResolvedValue([
            document(1, InventoryAttachmentLevel.PIECE),
            document(2, InventoryAttachmentLevel.KIND),
            document(3, InventoryAttachmentLevel.INVENTORY),
        ])
        const wrapper = await mountSuspended(ItemDocumentsPanel, {
            props: {itemId: 7, editable: true},
            global: {stubs: {AttachmentsPanel: true, MediaBrowseButton: true}},
        })
        await flushPromises()

        const rows = wrapper.findAll('[data-testid="attachment"]')
        expect(rows).toHaveLength(1)
        expect(rows[0]!.text()).toContain('doc-1.pdf')
    })
})
