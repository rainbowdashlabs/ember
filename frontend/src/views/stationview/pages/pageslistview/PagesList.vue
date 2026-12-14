/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import DragList from '@/components/input/DragList.vue'
import PageRow from './PageRow.vue'
import PublicSectionRow from './PublicSectionRow.vue'
import {siteEntryKey, type SiteEntry} from './siteEntries'
import type {PublicSectionResponse, StationPage} from '@/api/generated/schema'

/**
 * The pages of the organisation and the built-in pages of its public site in one list. Page managers drag the top
 * level into the order the public site shows.
 */
const props = defineProps<{
  entries: SiteEntry[]
  canEdit: boolean
  canManage: boolean
  landingPageId: number | null
}>()

const emit = defineEmits<{
  reorder: [fromIndex: number, toIndex: number]
  edit: [page: StationPage]
  duplicate: [page: StationPage]
  'change-visibility': [page: StationPage]
  'share-link': [page: StationPage]
  'set-landing': [page: StationPage]
  delete: [page: StationPage]
  'rename-section': [entry: PublicSectionResponse]
  'set-section-shown': [entry: PublicSectionResponse, shown: boolean]
}>()
</script>

<template>
  <DragList
      :items="props.entries"
      :key-fn="siteEntryKey"
      :disabled="!props.canManage"
      @reorder="(from: number, to: number) => emit('reorder', from, to)"
  >
    <template #default="{item}: {item: SiteEntry}">
      <PageRow
          v-if="item.kind === 'page'"
          :page="item.page"
          :depth="item.depth"
          :can-edit="props.canEdit"
          :can-manage="props.canManage"
          :landing-page-id="props.landingPageId"
          @edit="(p: StationPage) => emit('edit', p)"
          @duplicate="(p: StationPage) => emit('duplicate', p)"
          @change-visibility="(p: StationPage) => emit('change-visibility', p)"
          @share-link="(p: StationPage) => emit('share-link', p)"
          @set-landing="(p: StationPage) => emit('set-landing', p)"
          @delete="(p: StationPage) => emit('delete', p)"
      />
      <PublicSectionRow
          v-else
          :entry="item.section"
          :can-manage="props.canManage"
          @rename="(entry: PublicSectionResponse) => emit('rename-section', entry)"
          @set-shown="(entry: PublicSectionResponse, shown: boolean) => emit('set-section-shown', entry, shown)"
      />
    </template>
  </DragList>
</template>
