/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import {formatDate} from '@/util/format'
import type {BlockLine, GroupedBlock} from './types'

/**
 * One block on the list: its period, whether it stops all lending or what it holds back of which
 * inventories, and its reason. A number above what is there now is pointed out, since the block then
 * takes all of it. Lifting it is the screen's business, so the delete button only reports that it was
 * pressed.
 */
defineProps<{
  group: GroupedBlock
}>()

const emit = defineEmits<{
  delete: []
}>()

const {t} = useI18n()
const SHOWN_PIECES = 3

function whatOf(line: BlockLine): string {
  if (line.pieces.length > 0) {
    const shown = line.pieces.slice(0, SHOWN_PIECES).join(', ')
    const more = line.pieces.length - SHOWN_PIECES
    return more > 0 ? t('lending.blockMorePieces', {pieces: shown, count: more}) : shown
  }
  return line.kindName ?? t('lending.blockItemAll')
}

function amountOf(line: BlockLine): string {
  return t('lending.blockAmount', {count: line.quantity})
}

function shortfall(line: BlockLine): boolean {
  return line.quantity != null && line.stock != null && line.stock < line.quantity
}
</script>

<template>
  <NeutralContainer>
    <div class="flex flex-col sm:flex-row sm:items-start justify-between gap-2">
      <div class="min-w-0 flex-1">
        <div class="flex items-center gap-2 flex-wrap">
          <span class="font-medium">{{ formatDate(group.blockFrom) }} - {{ formatDate(group.blockTo) }}</span>
          <PrimaryBadge v-if="group.isFullBlock">{{ t('lending.blockScopeAll') }}</PrimaryBadge>
        </div>

        <ul v-if="group.lines.length > 0" class="mt-2 space-y-1">
          <li v-for="line in group.lines" :key="line.blockId" class="flex flex-wrap items-center gap-2 text-xs" data-testid="lending-block-line">
            <SecondaryBadge>{{ line.inventoryName }}</SecondaryBadge>
            <MutedText size="sm">{{ whatOf(line) }}</MutedText>
            <MutedText v-if="line.quantity != null" size="sm">· {{ amountOf(line) }}</MutedText>
            <MutedText v-if="shortfall(line)" size="sm" data-testid="lending-block-shortfall">({{ t('lending.blockTakesAll', {count: line.stock}) }})</MutedText>
          </li>
        </ul>

        <MutedText v-if="group.reason" tag="div" size="sm" class="mt-1">{{ group.reason }}</MutedText>
      </div>
      <DeleteButton @click="emit('delete')"/>
    </div>
  </NeutralContainer>
</template>
