/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import EditButton from '@/components/button/EditButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import type { WaitingListEntryWithScore } from '@/api/generated/schema'

const props = defineProps<{
  item: WaitingListEntryWithScore
}>()

const emit = defineEmits<{
  invite: [entryId: number]
  offerOtherDates: [entryId: number]
  backToWaiting: [entryId: number]
  moveToTesting: [entryId: number]
  withdraw: [entryId: number]
  navigateToEntry: [entryId: number]
  deleteEntry: [entry: WaitingListEntryWithScore]
}>()

const { t } = useI18n()

const invited = computed(() => props.item.entry.status === 'INVITED')
</script>

<template>
  <div class="flex items-center justify-end gap-1">
    <IconButton
      v-if="invited"
      icon="play"
      :label="t('waitingList.startTesting')"
      @click.stop="emit('moveToTesting', props.item.entry.id)"
    />
    <IconButton
      v-else-if="props.item.entry.status === 'WAITING'"
      icon="paper-plane"
      :label="t('waitingList.invite')"
      @click.stop="emit('invite', props.item.entry.id)"
    />
    <EditButton @click.stop="emit('navigateToEntry', props.item.entry.id)" />
    <ActionsMenu :label="t('waitingList.menu')" :test-id="`waitlist-menu-${props.item.entry.id}`">
      <DropdownMenuItem
        v-if="invited"
        :icon="['fas', 'calendar-days']"
        data-testid="waitlist-offer-other-dates"
        @click="emit('offerOtherDates', props.item.entry.id)"
      >
        {{ t('waitingList.offerOtherDates') }}
      </DropdownMenuItem>
      <DropdownMenuItem v-if="invited" :icon="['fas', 'rotate-left']" @click="emit('backToWaiting', props.item.entry.id)">
        {{ t('waitingList.backToWaiting') }}
      </DropdownMenuItem>
      <DropdownMenuItem
        v-if="invited"
        :icon="['fas', 'circle-xmark']"
        data-testid="waitlist-withdraw-invited"
        @click="emit('withdraw', props.item.entry.id)"
      >
        {{ t('waitingList.withdraw') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'trash']" destructive @click="emit('deleteEntry', props.item)">
        {{ t('common.delete') }}
      </DropdownMenuItem>
    </ActionsMenu>
  </div>
</template>
