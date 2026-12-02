/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SizeBadge from '@/components/badge/SizeBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type { InventoryItem } from '@/api/generated/schema'
import { itemNamePart, itemSizeLabel, type ItemLabelParts } from './itemLabel'

/**
 * The pieces one member holds from one inventory, the lost ones marked as such, and whether a
 * procurement for the member in that inventory is still open.
 */
defineProps<{
  items: InventoryItem[]
  parts: ItemLabelParts
  /** Whether an open procurement brings the member a piece of this inventory. */
  procuring?: boolean
}>()

const { t } = useI18n()
</script>

<template>
  <div v-if="items.length > 0 || procuring" class="flex flex-wrap items-center gap-1">
    <span v-for="item in items" :key="item.id"
          :class="item.lostAt ? 'text-error' : ''"
          class="inline-flex items-center gap-1 text-xs">
      <template v-if="itemNamePart(item, parts)">{{ itemNamePart(item, parts) }}</template>
      <SizeBadge v-if="itemSizeLabel(item, parts)" :lost="!!item.lostAt">{{ itemSizeLabel(item, parts) }}</SizeBadge>
      <span v-if="item.lostAt" class="text-[10px]">({{ t('inventoryMembers.lost') }})</span>
    </span>
    <InfoBadge v-if="procuring" data-testid="member-procuring">{{ t('inventoryMembers.procuring') }}</InfoBadge>
  </div>
  <MutedText v-else size="base">–</MutedText>
</template>
