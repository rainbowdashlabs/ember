/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import AttachmentsCard from '@/components/attachments/AttachmentsCard.vue'
import {useAttachments} from '@/components/attachments/useAttachments'
import {useSession} from '@/composables/useSession'
import type {InventoryAttachmentLevel} from '@/api/generated/schema'
import {documentPort} from './inventoryDocuments'

/**
 * The documents of an inventory, a kind or a piece while somebody who edits the inventory writes them: picked from
 * the media library of the station the screen acts for, labelled, kept internal, put in order or taken off. Every
 * change is saved at once. The same card as an appointment's files.
 */
const props = defineProps<{
  /** The address the documents are kept at. */
  at: string
  /** What these documents are for. */
  hint: string
  /** The levels the card lists and writes, all where left out; see {@link documentPort}. */
  levels?: readonly InventoryAttachmentLevel[]
  /** Whether the documents can be shown in lending, as those of a kind or a piece can. */
  lending?: boolean
  /** Drawn without a frame, as one section among the others of the form around it. */
  bare?: boolean
}>()

const {t} = useI18n()
const {sessionInfo, actingStation} = useSession()
const stationUid = computed(() => actingStation() ?? sessionInfo.value?.stationId ?? '')

const documents = useAttachments(() => documentPort(props.at, props.levels), t)

onMounted(documents.load)
watch(() => props.at, documents.load)
</script>

<template>
  <AttachmentsCard
      v-model:attachments="documents.attachments.value"
      :station-uid="stationUid"
      :title="t('inventory.documents.title')"
      :hint="hint"
      :internal-hint="t('inventory.documents.internalHint')"
      :lending-hint="lending ? t('inventory.documents.lendingHint') : undefined"
      :failure="documents.failure.value"
      :bare="bare"
      data-testid="inventory-documents"
      @add="documents.add"
      @save="documents.save"
      @remove="documents.remove"
      @reorder="documents.reorder"
  />
</template>
