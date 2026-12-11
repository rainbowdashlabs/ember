/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import IconButton from '@/components/button/IconButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import CategoryDirectionBadge from '@/components/finance/CategoryDirectionBadge.vue'
import type {CategoryNode} from '@/components/finance/categories'
import {ChangeSubject} from '@/api/generated/schema'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'

/**
 * One category in the tree, indented when it sits below another, with its direction, its history, a button to
 * change it and a menu to archive it or take it back into use and to delete it.
 */
defineProps<{
  node: CategoryNode
  /** Set while a category is being archived, so the archive entries cannot be pressed twice. */
  archiving?: boolean
}>()

const emit = defineEmits<{
  edit: []
  archive: []
  remove: []
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="flex items-center justify-between gap-3" :class="node.depth === 1 ? 'ml-6 sm:ml-10' : ''"
                    :data-testid="`finance-category-${node.category.id}`">
    <div class="flex min-w-0 flex-wrap items-center gap-2">
      <span :class="node.depth === 0 ? 'font-semibold' : ''">{{ node.category.name }}</span>
      <CategoryDirectionBadge :direction="node.category.direction"/>
      <SecondaryBadge v-if="node.category.archived">{{ t('finance.account.archived') }}</SecondaryBadge>
    </div>
    <div class="flex shrink-0 items-center gap-1">
      <ChangeHistory :subject="ChangeSubject.CATEGORY" :subject-id="node.category.id"/>
      <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-category-edit-${node.category.id}`" @click="emit('edit')"/>
      <ActionsMenu :label="t('finance.setup.categories.menu')" :test-id="`finance-category-menu-${node.category.id}`">
        <DropdownMenuItem :icon="node.category.archived ? ['fas', 'box-open'] : ['fas', 'box-archive']" :disabled="archiving"
                          :data-testid="`finance-category-archive-${node.category.id}`" @click="emit('archive')">
          {{ node.category.archived ? t('finance.setup.accounts.unarchive') : t('finance.setup.accounts.archive') }}
        </DropdownMenuItem>
        <DropdownMenuItem :icon="['fas', 'trash']" destructive :data-testid="`finance-category-remove-${node.category.id}`" @click="emit('remove')">
          {{ t('common.delete') }}
        </DropdownMenuItem>
      </ActionsMenu>
    </div>
  </NeutralContainer>
</template>
