/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useConfirmAction } from '@/composables/useConfirmAction'
import Modal from '@/components/feedback/Modal.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import EditButton from '@/components/button/EditButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import type { QuizCategory } from '@/api/generated/schema'
import { quiz } from '@/api'
import type { UsedCategory } from './catalogCategories'

defineProps<{
  /** The categories the catalog's questions carry; the others are offered when editing a question. */
  categories: UsedCategory[]
}>()

const emit = defineEmits<{
  updated: []
}>()

const { t } = useI18n()

const showCategoryModal = ref(false)
const newCategoryName = ref('')
const newCategoryDescription = ref('')

const showEditCategoryModal = ref(false)
const editCategoryId = ref<number | null>(null)
const editCategoryName = ref('')
const editCategoryDescription = ref('')

const {
  show: showDeleteCategoryModal,
  request: confirmDeleteCategory,
  confirm: deleteCategory,
} = useConfirmAction<QuizCategory>({
  onConfirm: category => quiz.deleteCategory(category.id),
  onSuccess: () => emit('updated'),
})

function openCategoryModal() {
  newCategoryName.value = ''
  newCategoryDescription.value = ''
  showCategoryModal.value = true
}

async function createCategory() {
  if (!newCategoryName.value.trim()) return
  await quiz.createCategory({ name: newCategoryName.value.trim(), description: newCategoryDescription.value.trim() })
  showCategoryModal.value = false
  emit('updated')
}

function openEditCategoryModal(category: QuizCategory) {
  editCategoryId.value = category.id
  editCategoryName.value = category.name
  editCategoryDescription.value = category.description || ''
  showEditCategoryModal.value = true
}

async function updateCategory() {
  if (!editCategoryId.value || !editCategoryName.value.trim()) return
  await quiz.updateCategory(editCategoryId.value, { name: editCategoryName.value.trim(), description: editCategoryDescription.value.trim() })
  showEditCategoryModal.value = false
  editCategoryId.value = null
  emit('updated')
}

</script>

<template>
  <div class="space-y-3">
    <div class="flex items-center justify-between flex-wrap gap-2">
      <SubHeader>{{ t('quiz.categories.title') }}</SubHeader>
      <SecondaryButton :icon="['fas', 'plus']" @click="openCategoryModal">
        {{ t('quiz.categories.create') }}
      </SecondaryButton>
    </div>
    <EmptyState v-if="categories.length === 0" compact>{{ t('quiz.categories.noneUsed') }}</EmptyState>
    <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2">
      <NeutralContainer v-for="{category, count} in categories" :key="category.id" class="!p-2" data-testid="catalog-category">
        <div class="flex items-center gap-2">
          <SecondaryBadge>{{ count }}</SecondaryBadge>
          <div class="flex-1 min-w-0">
            <span class="text-sm">{{ category.name }}</span>
            <p v-if="category.description" class="text-xs text-(--text-muted)">{{ category.description }}</p>
          </div>
          <EditButton @click="openEditCategoryModal(category)" />
          <DeleteButton @click="confirmDeleteCategory(category)" />
        </div>
      </NeutralContainer>
    </div>
  </div>

  <Modal v-model="showCategoryModal">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.categories.create') }}</SubHeader>
      <TextInput v-model="newCategoryName" :placeholder="t('quiz.categories.name')" />
      <TextAreaInput v-model="newCategoryDescription" :placeholder="t('quiz.categories.description')" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="showCategoryModal = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!newCategoryName.trim()" @click="createCategory">{{ t('common.save') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>

  <Modal v-model="showEditCategoryModal">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.categories.edit') }}</SubHeader>
      <TextInput v-model="editCategoryName" :placeholder="t('quiz.categories.name')" />
      <TextAreaInput v-model="editCategoryDescription" :placeholder="t('quiz.categories.description')" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="showEditCategoryModal = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!editCategoryName.trim()" @click="updateCategory">{{ t('common.save') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>

  <ConfirmDeleteModal
      v-model="showDeleteCategoryModal"
      :title="t('common.delete')"
      :message="t('quiz.categories.deleteConfirm')"
      @confirm="deleteCategory"
  />
</template>
