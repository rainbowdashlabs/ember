/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LendingBlockGroupTile from './lendingblocksview/LendingBlockGroupTile.vue'
import type {GroupedBlock} from './lendingblocksview/types'
import {groupBlocks, kindInventories} from './lendingblocksview/blockGroups'
import * as lending from '@/api/lending'
import {inventory, inventoryArts} from '@/api'
import type {BlockListing, Inventory} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {formatDate} from '@/util/format'

const routes = useInventoryRoutes()

const {t} = useI18n()
const router = useRouter()
const {loaded} = useSession()

const blocks = ref<BlockListing[]>([])
const inventories = ref<Inventory[]>([])
const kindNames = ref<ReadonlyMap<number, string>>(new Map())

const groupedBlocks = computed<GroupedBlock[]>(() => groupBlocks(blocks.value, {
  inventory: id => inventories.value.find(entry => entry.id === id)?.name ?? `#${id}`,
  kind: id => kindNames.value.get(id) ?? `#${id}`,
}))

const {loading, failure, reload: loadBlocks} = useAsyncLoader(async () => {
  if (!loaded.value) return
  const [listings, invs] = await Promise.all([lending.listBlocks(), inventory.listInventories()])
  const kinds = await Promise.all(kindInventories(listings).map(id => inventoryArts.listArts(id)))
  blocks.value = listings
  inventories.value = invs
  kindNames.value = new Map(kinds.flat().map(kind => [kind.id, kind.name]))
}, {errorMessageKey: 'lending.loadError'})

watch(loaded, (v) => {
  if (v) loadBlocks()
})

/**
 * Lifts a whole block, one row at a time, after asking unless shift is held.
 *
 * <p>It used to swallow whatever came back, so a refused lifting looked like a button that does
 * nothing. The rows are lifted one by one, so a failure halfway leaves the earlier ones gone, which is
 * why the list is fetched again whether it worked or not.
 */
const {show: showDeleteGroup, target: deletingGroup, requestDelete: handleDeleteGroup, confirm: confirmDeleteGroup} =
  useConfirmDelete<GroupedBlock>({
    onDelete: async group => {
      failure.value = null
      try {
        for (const id of group.blockIds) {
          await lending.deleteBlock(id)
        }
      } finally {
        await loadBlocks()
      }
    },
    failure,
  })
</script>

<template>
  <ViewContent
      :title="t('pages.inventory-lending-blocks.title')"
      :subtitle="t('pages.inventory-lending-blocks.subtitle')"
  >
    <div class="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2 mb-4">
      <ButtonRow pair>
        <SecondaryButton :icon="['fas', 'chevron-left']" @click="router.push({name: routes.lending})">
          {{ t('lending.backToList') }}
        </SecondaryButton>
        <PrimaryButton :icon="['fas', 'plus']" @click="router.push({name: routes.lendingBlocksCreate})">
          {{ t('lending.addBlock') }}
        </PrimaryButton>
      </ButtonRow>
    </div>

    <AsyncSection
        :empty="groupedBlocks.length === 0"
        :empty-message="t('lending.noBlocks')"
        :failure="failure"
        :loading="loading"
    >
      <div class="flex flex-col gap-2">
        <LendingBlockGroupTile v-for="group in groupedBlocks" :key="group.key" :group="group" @delete="handleDeleteGroup(group)"/>
      </div>
    </AsyncSection>

    <ConfirmDeleteModal
        v-model="showDeleteGroup"
        :message="t('lending.deleteBlockConfirm', {
          from: deletingGroup ? formatDate(deletingGroup.blockFrom) : '',
          to: deletingGroup ? formatDate(deletingGroup.blockTo) : '',
        })"
        @confirm="confirmDeleteGroup"
    />
  </ViewContent>
</template>
