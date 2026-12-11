/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import EditButton from '@/components/button/EditButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {PageVisibility, type StationPage} from '@/api/generated/schema'

const props = defineProps<{
  page: StationPage
  depth: number
  canEdit: boolean
  canManage: boolean
  landingPageId: number | null
}>()

const emit = defineEmits<{
  edit: [page: StationPage]
  duplicate: [page: StationPage]
  'change-visibility': [page: StationPage]
  'share-link': [page: StationPage]
  'set-landing': [page: StationPage]
  delete: [page: StationPage]
}>()

const {t} = useI18n()

const isPublic = computed(() => props.page.visibility === PageVisibility.PUBLIC)
const isUnlisted = computed(() => props.page.visibility === PageVisibility.UNLISTED)
</script>

<template>
  <NeutralContainer
      data-testid="page-row"
      class="flex items-center gap-3 my-1"
      :style="{marginLeft: `${props.depth * 1.5}rem`}"
  >
    <div class="flex-1 min-w-0 flex items-center gap-2 flex-wrap">
      <span class="font-medium truncate">{{ props.page.title }}</span>
      <span class="text-xs text-[var(--text-muted)]">/{{ props.page.slug }}</span>
      <SuccessBadge v-if="isPublic">{{ t('stationPages.published') }}</SuccessBadge>
      <InfoBadge v-else-if="isUnlisted">{{ t('stationPages.unlisted') }}</InfoBadge>
      <SecondaryBadge v-else>{{ t('stationPages.draft') }}</SecondaryBadge>
      <font-awesome-icon
          v-if="props.landingPageId === props.page.id"
          :icon="['fas', 'star']"
          class="h-4 w-4 text-info-accent"
          :title="t('stationPages.landingPage')"
      />
    </div>

    <div class="flex items-center gap-1 shrink-0">
      <EditButton v-if="props.canEdit" @click="emit('edit', props.page)"/>
      <ActionsMenu v-if="props.canEdit || props.canManage" :label="t('stationPages.menu')" :test-id="`page-menu-${props.page.id}`">
        <DropdownMenuItem v-if="props.canEdit" :icon="['fas', 'clone']" @click="emit('duplicate', props.page)">
          {{ t('stationPages.duplicate') }}
        </DropdownMenuItem>
        <DropdownMenuItem v-if="props.canManage" :icon="['fas', 'eye']" @click="emit('change-visibility', props.page)">
          {{ t('stationPages.changeVisibility') }}
        </DropdownMenuItem>
        <DropdownMenuItem v-if="props.canManage && isUnlisted" :icon="['fas', 'link']" @click="emit('share-link', props.page)">
          {{ t('stationPages.shareLink') }}
        </DropdownMenuItem>
        <DropdownMenuItem
            v-if="props.canManage"
            :icon="['fas', 'star']"
            icon-class="text-info-accent"
            :disabled="((!isPublic || props.page.parentId != null) && props.landingPageId !== props.page.id)"
            @click="emit('set-landing', props.page)"
        >
          {{ t('stationPages.setLandingPage') }}
        </DropdownMenuItem>
        <DropdownMenuItem v-if="props.canManage" :icon="['fas', 'trash']" destructive @click="emit('delete', props.page)">
          {{ t('common.delete') }}
        </DropdownMenuItem>
      </ActionsMenu>
    </div>
  </NeutralContainer>
</template>
