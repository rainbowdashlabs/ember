/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import MutedText from '@/components/typography/MutedText.vue'
import type {EventBreak} from '@/api/generated/schema'
import {breakPeriod} from '@/util/eventBreaks'

/** A break of the organisation as a line of its own between the dates of a batch. */
defineProps<{
  eventBreak: EventBreak
  /** How many columns the table has, all of which the line spans. */
  columns: number
}>()
</script>

<template>
  <tr class="border-b border-(--border) bg-(--bg-accent)" data-testid="batch-break">
    <td :colspan="columns" class="px-2 py-1">
      <MutedText tag="span" size="sm">
        <font-awesome-icon :icon="['fas', 'umbrella-beach']" class="mr-1"/>
        {{ eventBreak.name }} · {{ breakPeriod(eventBreak) }}
      </MutedText>
    </td>
  </tr>
</template>
