/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import PagesList from './PagesList.vue'
import CreatePageModal from './CreatePageModal.vue'
import type {PublicSectionResponse, StationPage} from '@/api/generated/schema'
import type {Failure} from '@/util/failure'
import type {SiteEntry} from './siteEntries'

const showCreateModal = defineModel<boolean>('showCreateModal', {required: true})
const newTitle = defineModel<string>('newTitle', {required: true})
const newParentId = defineModel<string>('newParentId', {required: true})
const showDeleteModal = defineModel<boolean>('showDeleteModal', {required: true})

const props = defineProps<{
  canEdit: boolean
  canManage: boolean
  loading: boolean
  /** What the last action or load ran into, described, or nothing where nothing has. */
  failure: Failure | null
  entries: SiteEntry[]
  landingPageId: number | null
  topLevelPages: StationPage[]
  deleteTarget: StationPage | null
}>()

const emit = defineEmits<{
  'open-create': []
  'confirm-create': []
  reorder: [fromIndex: number, toIndex: number]
  edit: [page: StationPage]
  duplicate: [page: StationPage]
  'change-visibility': [page: StationPage]
  'share-link': [page: StationPage]
  'set-landing': [page: StationPage]
  'request-delete': [page: StationPage]
  'confirm-delete': []
  'rename-section': [entry: PublicSectionResponse]
  'set-section-shown': [entry: PublicSectionResponse, shown: boolean]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between flex-wrap gap-2">
      <SubHeader>{{ t('stationPages.title') }}</SubHeader>
      <PrimaryButton v-if="props.canEdit" @click="emit('open-create')">
        <font-awesome-icon :icon="['fas', 'plus']" class="mr-1"/>
        {{ t('stationPages.createPage') }}
      </PrimaryButton>
    </div>

    <Spinner v-if="props.loading" size="lg"/>
    <FailureAlert :failure="props.failure"/>

    <EmptyState v-if="!props.loading && props.topLevelPages.length === 0">
      {{ t('stationPages.empty') }}
    </EmptyState>

    <PagesList
        v-if="!props.loading && props.entries.length > 0"
        :entries="props.entries"
        :can-edit="props.canEdit"
        :can-manage="props.canManage"
        :landing-page-id="props.landingPageId"
        @reorder="(from: number, to: number) => emit('reorder', from, to)"
        @edit="(p: StationPage) => emit('edit', p)"
        @duplicate="(p: StationPage) => emit('duplicate', p)"
        @change-visibility="(p: StationPage) => emit('change-visibility', p)"
        @share-link="(p: StationPage) => emit('share-link', p)"
        @set-landing="(p: StationPage) => emit('set-landing', p)"
        @delete="(p: StationPage) => emit('request-delete', p)"
        @rename-section="(entry: PublicSectionResponse) => emit('rename-section', entry)"
        @set-section-shown="(entry: PublicSectionResponse, shown: boolean) => emit('set-section-shown', entry, shown)"
    />

    <CreatePageModal
        v-model="showCreateModal"
        v-model:title="newTitle"
        v-model:parent-id="newParentId"
        :top-level-pages="props.topLevelPages"
        @confirm="emit('confirm-create')"
    />

    <ConfirmDeleteModal
        v-model="showDeleteModal"
        :message="t('stationPages.deleteConfirm', {title: props.deleteTarget?.title})"
        @confirm="emit('confirm-delete')"
    />
  </div>
</template>
