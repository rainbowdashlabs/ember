/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, onBeforeUnmount} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import Modal from '@/components/feedback/Modal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import type {ColumnResponse as ChecklistColumn} from '@/api/generated/schema'
import {useConfirmAction} from '@/composables/useConfirmAction'

const props = defineProps<{
  column: ChecklistColumn
  filter: 'any' | 'checked' | 'unchecked'
  visibleCount: number
  readOnly?: boolean
}>()

const emit = defineEmits<{
  'set-filter': [value: 'any' | 'checked' | 'unchecked']
  edit: []
  'bulk-tick': []
  'bulk-clear': []
}>()

const {t} = useI18n()
const menuOpen = ref(false)
const confirmTick = ref(false)

/** Clearing the ticks of every shown row asks first, unless shift is held. */
const {show: confirmClear, request: requestBulkClear, confirm: applyBulkClear} = useConfirmAction<true>({
  onConfirm: async () => {
    emit('bulk-clear')
  },
})

function toggleMenu() {
  menuOpen.value = !menuOpen.value
}

function pickFilter(value: 'any' | 'checked' | 'unchecked') {
  emit('set-filter', value)
  menuOpen.value = false
}

function askBulkTick() {
  menuOpen.value = false
  confirmTick.value = true
}

function askBulkClear() {
  menuOpen.value = false
  requestBulkClear(true)
}

function applyBulkTick() {
  emit('bulk-tick')
  confirmTick.value = false
}

function onClickOutside(event: MouseEvent) {
  const target = event.target as HTMLElement
  if (!target.closest(`[data-col-menu="${props.column.id}"]`)) menuOpen.value = false
}

document.addEventListener('click', onClickOutside)
onBeforeUnmount(() => document.removeEventListener('click', onClickOutside))
</script>

<template>
  <th
      class="px-2 py-1 border-b border-bg-light-accent dark:border-bg-dark-accent min-w-[180px] text-left align-top"
      :data-col-menu="column.id"
  >
    <div class="text-left">
      <div class="flex items-center gap-1">
        <span class="font-semibold truncate">{{ column.label }}</span>
        <font-awesome-icon v-if="column.feeTieCleared" :icon="['fas', 'link-slash']" class="text-(--text-muted)" :title="t('checklist.columnFeeCleared')"
                           :data-testid="`checklist-column-fee-cleared-${column.id}`"/>
        <div class="relative">
          <IconButton :icon="['fas', 'ellipsis']" :label="t('checklist.editColumn')" @click="toggleMenu"/>
          <div
              v-if="menuOpen"
              class="absolute left-0 mt-1 z-10 min-w-[200px] rounded-theme border border-bg-light-accent bg-bg-light shadow dark:border-bg-dark-accent dark:bg-bg-dark"
          >
            <DropdownMenuItem :icon="['fas', 'filter']" @click="pickFilter('any')">{{ t('checklist.filterAny') }}</DropdownMenuItem>
            <DropdownMenuItem :icon="['fas', 'square-check']" @click="pickFilter('checked')">{{ t('checklist.filterChecked') }}</DropdownMenuItem>
            <DropdownMenuItem :icon="['fas', 'square']" @click="pickFilter('unchecked')">{{ t('checklist.filterUnchecked') }}</DropdownMenuItem>
            <template v-if="!readOnly">
              <DropdownMenuItem :icon="['fas', 'check-double']" @click="askBulkTick">{{ t('checklist.bulkTickShown') }}</DropdownMenuItem>
              <DropdownMenuItem :icon="['fas', 'xmark']" @click="askBulkClear">{{ t('checklist.bulkClearShown') }}</DropdownMenuItem>
              <DropdownMenuItem :icon="['fas', 'pen']" @click="emit('edit'); menuOpen = false">{{ t('checklist.editColumn') }}</DropdownMenuItem>
            </template>
          </div>
        </div>
      </div>
      <div v-if="column.description" class="text-xs text-(--text-muted) mt-0.5">{{ column.description }}</div>
      <div class="text-xs text-(--text-muted) mt-0.5">
        <span v-if="filter === 'checked'">{{ t('checklist.filterChecked') }}</span>
        <span v-else-if="filter === 'unchecked'">{{ t('checklist.filterUnchecked') }}</span>
        <span v-else>{{ t('checklist.filterAny') }}</span>
      </div>
    </div>

    <Modal v-model="confirmTick" size="sm">
      <div class="space-y-3">
        <div class="font-semibold">{{ t('checklist.bulkConfirmTickTitle') }}</div>
        <p>{{ t('checklist.bulkConfirmMessage', {count: visibleCount}) }}</p>
        <ButtonRow pair align="end">
          <SecondaryButton @click="confirmTick = false">{{ t('checklist.cancel') }}</SecondaryButton>
          <PrimaryButton @click="applyBulkTick">{{ t('checklist.bulkTickShown') }}</PrimaryButton>
        </ButtonRow>
      </div>
    </Modal>

    <ConfirmDeleteModal
        v-model="confirmClear"
        :title="t('checklist.bulkConfirmClearTitle')"
        :message="t('checklist.bulkConfirmMessage', {count: visibleCount})"
        :confirm-label="t('checklist.bulkClearShown')"
        neutral
        @confirm="applyBulkClear"
    />
  </th>
</template>
