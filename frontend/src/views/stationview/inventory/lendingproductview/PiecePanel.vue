/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import Modal from '@/components/feedback/Modal.vue'
import PieceThumb from '@/components/inventory/PieceThumb.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import {LendingDocumentOwner, type RemotePiece} from '@/api/generated/schema'
import {useI18n} from 'vue-i18n'
import RemoteAttachmentsCard from '@/components/attachments/RemoteAttachmentsCard.vue'
import {productDocumentReader} from './productDocuments'
import {offerLook} from '@/util/offerLook'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import AvailabilityCalendar from './AvailabilityCalendar.vue'
import ProductDescription from './ProductDescription.vue'
import SharedValues from './SharedValues.vue'

/** One single piece in detail: its photo, its whole description and its own calendar. */
const open = defineModel<boolean>({required: true})
const props = defineProps<{
  piece: RemotePiece
  stationUid: string
  inventoryId: number
  dateFrom: string
  dateTo: string
  /** The catalog the piece comes from, where it is not the one of the page. */
  source?: CatalogSource
}>()

const emit = defineEmits<{
  pick: [from: string, to: string]
}>()

const {t} = useI18n()
const source = useCatalogSource(() => props.source)

const look = computed(() => offerLook({
  stationId: props.stationUid,
  pictureKey: props.piece.pictureKey,
  icon: null,
  color: null,
  homogeneous: false,
}, source.value.pictureUrl, 512))
const rows = computed(() => [{key: 'piece', label: props.piece.name}])

/** The documents the partner shows with this piece. */
const documents = computed(() => productDocumentReader(
    source.value,
    props.stationUid,
    props.inventoryId,
    document => document.owner === LendingDocumentOwner.PIECE && document.ownerId === props.piece.itemId,
))
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <div class="flex aspect-[4/3] items-center justify-center overflow-hidden rounded-theme bg-bg-light-accent/40 dark:bg-bg-dark-accent/40">
        <PieceThumb v-bind="look" fit="contain"/>
      </div>
      <SectionHeader>{{ piece.name }}</SectionHeader>
      <ProductDescription :text="piece.description"/>
      <SharedValues :fields="piece.fields"/>
      <RemoteAttachmentsCard :reader="documents" :title="t('inventory.documents.title')"
                             data-testid="lending-piece-documents"/>
      <AvailabilityCalendar
          :date-from="dateFrom"
          :date-to="dateTo"
          :station-uid="stationUid"
          :inventory-id="inventoryId"
          :item-id="piece.itemId"
          :rows="rows"
          @pick="(from, to) => emit('pick', from, to)"
      />
    </div>
  </Modal>
</template>
