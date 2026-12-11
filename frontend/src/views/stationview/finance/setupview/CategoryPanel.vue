/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import type {FinanceCategory} from '@/api/generated/schema'
import {removeCategory, setCategoryArchived} from '@/api/finance'
import {categoryTree} from '@/components/finance/categories'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import CategoryDialog from './CategoryDialog.vue'
import CategoryRow from './CategoryRow.vue'

/**
 * The categories money is booked under, as a tree one level deep: adding and changing them,
 * archiving one no longer used or taking it back, and deleting one with its budgets. A category with
 * others below it is refused deletion by the server, which the panel shows.
 */
const props = defineProps<{
  categories: FinanceCategory[]
  onChanged: () => Promise<void> | void
}>()

const {t} = useI18n()
const dialogOpen = ref(false)
const editing = ref<FinanceCategory | null>(null)
const tree = computed(() => categoryTree(props.categories))

function openDialog(category: FinanceCategory | null) {
  editing.value = category
  dialogOpen.value = true
}

const archiving = useAsyncAction(async (category: FinanceCategory) => {
  await setCategoryArchived(category.id, !category.archived)
  await props.onChanged()
})

const {show: removeOpen, target: removing, requestDelete, confirm: confirmRemove, failure} = useConfirmDelete<FinanceCategory>({
  onDelete: category => removeCategory(category.id),
  onSuccess: () => props.onChanged(),
})
</script>

<template>
  <div class="space-y-4">
    <PrimaryButton :icon="['fas', 'plus']" data-testid="finance-category-create" @click="openDialog(null)">
      {{ t('finance.setup.categories.create') }}
    </PrimaryButton>
    <FailureAlert :failure="failure ?? archiving.failure.value"/>
    <EmptyState v-if="tree.length === 0" :message="t('finance.setup.categories.empty')"/>
    <div class="space-y-2">
      <CategoryRow v-for="node in tree" :key="node.category.id" :node="node" :archiving="archiving.running.value"
                   @edit="openDialog(node.category)" @archive="archiving.run(node.category)" @remove="requestDelete(node.category)"/>
    </div>
    <CategoryDialog v-model="dialogOpen" :category="editing" :categories="categories" :on-saved="onChanged"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.setup.categories.removeConfirm', {name: removing?.name ?? ''})"
                        confirm-test-id="finance-category-remove-confirm" @confirm="confirmRemove"/>
  </div>
</template>
