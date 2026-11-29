/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import BlockCoverPicker from '@/components/inventory/BlockCoverPicker.vue'
import {blockTargetOf, coverPiecesOf, coverReady, wholeCover, type BlockCover, type CoverKind, type CoverPiece} from '@/components/inventory/blockCover'
import * as lending from '@/api/lending'
import {inventory} from '@/api'
import {StationPermission} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate} from '@/util/format'

/**
 * Sets the days a drag covered aside with a reason: for the whole station, or for one product or one kind
 * of it, all of it, a number of its pieces, or on a product chosen pieces. The kinds come from the
 * calendar row; the pieces are read only once chosen pieces are picked, and that is offered only to
 * whoever may read the inventory.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  from: string
  to: string
  /** The product to block, or null for the whole station. */
  inventoryId: number | null
  /** The kind to block, or null for the product or the station. */
  artId: number | null
  /** The kinds of the product, to narrow a block of it to one. */
  kinds: CoverKind[]
  /** What is blocked, as the reader knows it. */
  label: string
}>()

const emit = defineEmits<{
  created: []
}>()

const {t} = useI18n()
const reasonId = useId()
const reason = ref('')
const cover = ref<BlockCover>(wholeCover(props.artId))
const pieces = ref<CoverPiece[] | null>(null)
const {hasPermission} = useSession()
const mayPick = computed(() => hasPermission(StationPermission.INVENTORY_READ))

const {loading, failure: loadFailure, reload} = useAsyncLoader(async (isCurrent) => {
  const inventoryId = props.inventoryId
  if (inventoryId === null) return
  const items = await inventory.listItems(inventoryId)
  if (isCurrent()) pieces.value = coverPiecesOf(items)
}, {autoLoad: false})

watch(open, value => {
  if (!value) return
  reason.value = ''
  cover.value = wholeCover(props.artId)
}, {immediate: true})

watch(() => cover.value.mode, mode => {
  if (mode === 'PIECES' && pieces.value === null) void reload()
})

const ready = computed(() => props.inventoryId === null || coverReady(cover.value))

const {run, running, failure} = useAsyncAction(async () => {
  const target = props.inventoryId === null ? {} : blockTargetOf(props.inventoryId, cover.value)
  await lending.createBlock({...target, blockFrom: props.from, blockTo: props.to, reason: reason.value})
  open.value = false
  emit('created')
})
</script>

<template>
  <Modal v-model="open" data-confirm-always>
    <div class="space-y-3" data-testid="lending-calendar-create-block">
      <SectionHeader>{{ t('lendingCalendarPage.blockTitle') }}</SectionHeader>
      <MutedText tag="p">{{ t('lendingCalendarPage.blockWhat', {what: label, from: formatDate(from), to: formatDate(to)}) }}</MutedText>
      <BlockCoverPicker v-if="inventoryId !== null" v-model="cover" :kinds="kinds" :pieces="pieces ?? []"
                        :kind-fixed="artId !== null" :pieces-allowed="mayPick" :pieces-loading="pieces === null"/>
      <Spinner v-if="loading" size="sm"/>
      <FieldLabel :for="reasonId">{{ t('lendingCalendarPage.reason') }}</FieldLabel>
      <TextInput :id="reasonId" v-model="reason" :placeholder="t('lendingCalendarPage.reasonPlaceholder')"/>
      <FailureAlert :failure="loadFailure ?? failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'calendar-xmark']" :disabled="running || !ready" @click="run()">{{ t('lendingCalendarPage.block') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
