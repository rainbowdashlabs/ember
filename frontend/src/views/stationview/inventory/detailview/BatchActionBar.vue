/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import {StationPermission, type InventoryArt, type PieceBatchResult} from '@/api/generated/schema'
import {showToast} from '@/util/toast'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {inventory} from '@/api'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useSession} from '@/composables/useSession'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {Failure} from '@/util/failure'
import BatchArtModal from './batchactionbar/BatchArtModal.vue'
import BatchFieldModal from './batchactionbar/BatchFieldModal.vue'
import BatchPlaceModal from './batchactionbar/BatchPlaceModal.vue'
import BatchTagModal, {type BatchTagMode} from './batchactionbar/BatchTagModal.vue'

/**
 * What can be done to every ticked piece at once, held at the bottom of the list while anything is
 * ticked.
 *
 * <p>The selection stays after a change, so a kind and a tag can be given to the same pieces one
 * after the other. Setting a kind is offered only where the drawer is sorted into kinds. Ticked
 * pieces the search currently hides are changed as well, which is why the bar counts them.
 *
 * <p>It stands above the round buttons at the bottom right, and on a phone the actions are icons in
 * one line, so the bar does not cover the list it works on.
 */
const props = defineProps<{
  inventoryId: number
  itemIds: number[]
  arts: InventoryArt[]
  /** Whether the inventory is a drawer of different things, which is what kinds are for. */
  offersArt: boolean
  /** How many of the ticked pieces the search or a filter hides right now. */
  hiddenCount: number
}>()

const emit = defineEmits<{
  changed: []
  clear: []
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const artOpen = ref(false)
const placeOpen = ref(false)
const fieldOpen = ref(false)
const tagOpen = ref(false)
const tagMode = ref<BatchTagMode>('add')

interface BarAction {
  key: string
  icon: string[]
  label: string
  run: () => void
}

const actions = computed<BarAction[]>(() => [
  ...(props.offersArt
      ? [{key: 'set-art', icon: ['fas', 'layer-group'], label: t('inventory.batch.setArt'), run: openArt}]
      : []),
  ...(hasPermission(StationPermission.INVENTORY_STORAGE)
      ? [{key: 'set-place', icon: ['fas', 'box-open'], label: t('inventory.batch.setPlace'), run: () => { placeOpen.value = true }}]
      : []),
  {key: 'set-field', icon: ['fas', 'pen-to-square'], label: t('inventory.batch.setField'), run: () => { fieldOpen.value = true }},
  {key: 'add-tag', icon: ['fas', 'tag'], label: t('inventory.batch.addTag'), run: () => openTags('add')},
  {key: 'remove-tag', icon: ['fas', 'tags'], label: t('inventory.batch.removeTag'), run: () => openTags('remove')},
  {key: 'clear-ids', icon: ['fas', 'eraser'], label: t('inventory.batch.clearIds'), run: () => requestClearIds(props.itemIds)},
  {key: 'clear', icon: ['fas', 'xmark'], label: t('inventory.batch.clear'), run: () => emit('clear')},
])

function openArt() {
  artOpen.value = true
}

function openTags(mode: BatchTagMode) {
  tagMode.value = mode
  tagOpen.value = true
}

function artDone(changed: number) {
  showToast(t('inventory.batch.artDone', {count: changed}), 'success')
  emit('changed')
}

/** Shows how many pieces a change reached and how many it left, then lets the list catch up. */
function batchDone(result: PieceBatchResult) {
  showToast(t('inventory.batch.done', {set: result.set, skipped: result.skipped}), 'success')
  emit('changed')
}

/** Taking ids away cannot be undone from the list, so it is confirmed first. */
const clearFailure = ref<Failure | null>(null)
const {show: clearingIds, target: clearTarget, request: requestClearIds, confirm: confirmClearIds} =
    useConfirmAction<number[]>({
      onConfirm: async ids => {
        clearFailure.value = null
        batchDone(await inventory.clearIdsBatch(props.inventoryId, ids))
      },
      failure: clearFailure,
    })

function tagsDone() {
  showToast(t(tagMode.value === 'add' ? 'inventory.batch.tagsAdded' : 'inventory.batch.tagsRemoved',
      {count: props.itemIds.length}), 'success')
  emit('changed')
}
</script>

<template>
  <div v-if="itemIds.length > 0" class="sticky bottom-20 z-10" data-testid="batch-action-bar">
    <FailureAlert :failure="clearFailure" class="mb-2"/>
    <NeutralContainer class="flex items-center justify-between gap-2 shadow-lg">
      <div class="min-w-0">
        <span class="text-sm font-medium">{{ t('inventory.batch.selected', {count: itemIds.length}) }}</span>
        <MutedText v-if="hiddenCount > 0" size="xs" tag="p" data-testid="batch-hidden-count">
          {{ t('inventory.batch.hidden', {count: hiddenCount}) }}
        </MutedText>
      </div>
      <div class="flex items-center gap-1 sm:hidden">
        <IconButton v-for="action in actions" :key="action.key" :data-testid="`batch-${action.key}`"
                    :icon="action.icon" :label="action.label" @click="action.run"/>
      </div>
      <div class="hidden flex-wrap justify-end gap-2 sm:flex">
        <SecondaryButton v-for="action in actions" :key="action.key" :icon="action.icon" @click="action.run">
          {{ action.label }}
        </SecondaryButton>
      </div>
    </NeutralContainer>
    <BatchArtModal v-model="artOpen" :arts="arts" :inventory-id="inventoryId" :item-ids="itemIds" @done="artDone"/>
    <BatchTagModal v-model="tagOpen" :inventory-id="inventoryId" :item-ids="itemIds" :mode="tagMode" @done="tagsDone"/>
    <BatchPlaceModal v-model="placeOpen" :inventory-id="inventoryId" :item-ids="itemIds" @done="batchDone"/>
    <BatchFieldModal v-model="fieldOpen" :inventory-id="inventoryId" :item-ids="itemIds" @done="batchDone"/>
    <ConfirmDeleteModal v-model="clearingIds" confirm-test-id="batch-clear-ids-confirm"
                        :message="t('inventory.batch.clearIdsConfirm', {count: clearTarget?.length ?? 0})"
                        :confirm-label="t('inventory.batch.clearIdsAction')" @confirm="confirmClearIds"/>
  </div>
</template>
