/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import BlockCoverPicker from '@/components/inventory/BlockCoverPicker.vue'
import type {BlockCover} from '@/components/inventory/blockCover'
import type {BlockEntry} from './types'

/** One inventory of the block being written, with what of it is held back: all, a number, or chosen pieces. */
defineProps<{
  entry: BlockEntry
}>()

const emit = defineEmits<{
  remove: [inventoryId: number]
  cover: [cover: BlockCover]
}>()
</script>

<template>
  <NeutralContainer data-testid="block-entry">
    <div class="flex items-center justify-between mb-2">
      <SubHeader>{{ entry.inventoryName }}</SubHeader>
      <DeleteButton @click="emit('remove', entry.inventoryId)"/>
    </div>
    <Spinner v-if="entry.loadingItems" size="sm"/>
    <BlockCoverPicker v-else :model-value="entry.cover" :kinds="entry.kinds" :pieces="entry.pieces" @update:model-value="cover => emit('cover', cover)"/>
  </NeutralContainer>
</template>
