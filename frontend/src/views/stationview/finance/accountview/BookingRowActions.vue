/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import {BookingAction, type BookingLine} from '@/api/generated/schema'

/**
 * What the reader may do with one booking, exactly as the server marks it: changing it as a button of its own, and
 * moving it to another fund, issuing a donation receipt and deleting it from its menu. The menu is left out when
 * none of those three is allowed.
 */
const props = defineProps<{
  row: BookingLine
}>()

const emit = defineEmits<{
  edit: []
  move: []
  receipt: []
  remove: []
}>()

const {t} = useI18n()

const id = computed(() => props.row.booking.id)

function allows(action: BookingAction): boolean {
  return props.row.actions.includes(action)
}

const hasMenu = computed(() => [BookingAction.MOVE, BookingAction.ISSUE_RECEIPT, BookingAction.DELETE].some(allows))
</script>

<template>
  <div class="flex items-center gap-1">
    <IconButton v-if="allows(BookingAction.EDIT)" :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-booking-edit-${id}`"
                @click="emit('edit')"/>
    <ActionsMenu v-if="hasMenu" :label="t('finance.bookings.menu')" :test-id="`finance-booking-menu-${id}`">
      <DropdownMenuItem v-if="allows(BookingAction.MOVE)" :icon="['fas', 'arrow-right-arrow-left']" :data-testid="`finance-booking-move-${id}`"
                        @click="emit('move')">
        {{ t('finance.funds.moveTo') }}
      </DropdownMenuItem>
      <DropdownMenuItem v-if="allows(BookingAction.ISSUE_RECEIPT)" :icon="['fas', 'receipt']" :data-testid="`finance-booking-receipt-${id}`"
                        @click="emit('receipt')">
        {{ t('finance.documents.issueReceipt') }}
      </DropdownMenuItem>
      <DropdownMenuItem v-if="allows(BookingAction.DELETE)" :icon="['fas', 'trash']" destructive :data-testid="`finance-booking-remove-${id}`"
                        @click="emit('remove')">
        {{ t('common.delete') }}
      </DropdownMenuItem>
    </ActionsMenu>
  </div>
</template>
