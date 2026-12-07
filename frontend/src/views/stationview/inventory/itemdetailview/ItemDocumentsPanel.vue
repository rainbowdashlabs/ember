/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import AttachmentsPanel from '@/components/attachments/AttachmentsPanel.vue'
import InventoryDocumentsCard from '@/components/inventory/InventoryDocumentsCard.vue'
import {documentMarks, documentReader} from '@/components/inventory/inventoryDocuments'
import {InventoryAttachmentLevel} from '@/api/generated/schema'
import {pieceDocumentsAt} from '@/api/inventoryDocuments'

/**
 * The documents of a piece: its own, then its kind's, then its inventory's. Whoever edits the piece writes its own
 * documents in place and reads the kind's and the inventory's below them; everybody else reads all of them, the
 * kind's and the inventory's marked as such. The server answers only what the reader may have, so a station that
 * holds the piece for another reads its open documents.
 */
const props = defineProps<{
  itemId: number
  /** Whether the reader writes the piece's own documents. */
  editable: boolean
}>()

const {t} = useI18n()

const at = computed(() => pieceDocumentsAt(props.itemId))
const marks = computed(() => documentMarks(t))
const own = [InventoryAttachmentLevel.PIECE]
const inherited = computed(() => documentReader(
    at.value, marks.value, [InventoryAttachmentLevel.KIND, InventoryAttachmentLevel.INVENTORY]))
const all = computed(() => documentReader(at.value, marks.value))
</script>

<template>
  <template v-if="editable">
    <InventoryDocumentsCard :at="at" :levels="own" lending :hint="t('inventory.documents.pieceHint')"/>
    <AttachmentsPanel :reader="inherited" :title="t('inventory.documents.inheritedTitle')"/>
  </template>
  <AttachmentsPanel v-else :reader="all" :title="t('inventory.documents.title')"/>
</template>
