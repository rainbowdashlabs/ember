/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LendingShareRow from '@/views/stationview/inventory/lendingsharesview/LendingShareRow.vue'
import LendingShareModal from '@/components/lending/LendingShareModal.vue'
import * as lending from '@/api/lending'
import type {ShareTarget} from '@/api/lending'
import {LendingAudience, type ShareDetail} from '@/api/generated/schema'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import {useRouteQueryRef} from '@/composables/useRouteQueryRef'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

const {t} = useI18n()

/** Every rule of the offer at one level, kept in the address: partner stations, the members or the public. */
const LEVELS = [LendingAudience.PARTNERS, LendingAudience.MEMBERS, LendingAudience.PUBLIC] as const
const audienceRaw = useRouteQueryRef('audience', LendingAudience.PARTNERS)
const audience = computed<LendingAudience>(() => LEVELS.find(level => level === audienceRaw.value) ?? LendingAudience.PARTNERS)

const shares = ref<ShareDetail[]>([])

const {loading, failure, reload: load} = useAsyncLoader(async (isCurrent) => {
  const read = await lending.listShares(audience.value)
  if (isCurrent()) shares.value = read
})
watch(audience, () => { void load() })

const offered = computed(() => shares.value.filter(s => s.share.shareGrant === 'GRANT'))
const withheld = computed(() => shares.value.filter(s => s.share.shareGrant === 'WITHHOLD'))

const editing = ref<ShareDetail | null>(null)
const editorOpen = ref(false)

function labelOf(detail: ShareDetail): string {
  if (detail.share.itemId != null) {
    const internal = detail.itemInternalId ? ` (${detail.itemInternalId})` : ''
    return `${detail.itemName ?? t('common.unknown')}${internal}`
  }
  if (detail.share.artId != null) return detail.artName ?? t('common.unknown')
  return detail.inventoryName ?? t('common.unknown')
}

function targetOf(detail: ShareDetail): ShareTarget {
  if (detail.share.itemId != null) return 'item'
  if (detail.share.artId != null) return 'art'
  return 'inventory'
}

function targetIdOf(detail: ShareDetail): number {
  return detail.share.itemId ?? detail.share.artId ?? detail.share.inventoryId ?? 0
}

function edit(detail: ShareDetail) {
  editing.value = detail
  editorOpen.value = true
}

watch(editorOpen, (open) => {
  if (!open) editing.value = null
})
</script>

<template>
  <ViewContent
      :title="t('pages.inventory-lending-shares.title')"
      :subtitle="t('pages.inventory-lending-shares.subtitle')"
  >
    <div class="mb-4 flex flex-wrap gap-1" role="group" :aria-label="t('lendingOffer.audienceLabel')">
      <SelectionToggleButton v-for="option in LEVELS" :key="option" :selected="audience === option"
                             :data-testid="`lending-shares-audience-${option}`" @toggle="audienceRaw = option">
        {{ t(`lendingOffer.audience.${option}`) }}
      </SelectionToggleButton>
    </div>
    <AsyncSection
        :empty="shares.length === 0"
        :empty-message="t(`lendingShare.nothingOfferedTo.${audience}`)"
        :failure="failure"
        :loading="loading"
    >
      <MutedText class="mb-4 block">{{ t('lendingShare.overviewHint') }}</MutedText>

      <template v-if="offered.length > 0">
        <SubHeader class="mb-2">{{ t('lendingShare.offered') }}</SubHeader>
        <div class="flex flex-col gap-2 mb-6" data-testid="lending-shares-offered">
          <LendingShareRow
              v-for="detail in offered"
              :key="detail.share.id"
              :detail="detail"
              :label="labelOf(detail)"
              :audience="audience"
              @edit="edit(detail)"
          />
        </div>
      </template>

      <template v-if="withheld.length > 0">
        <SubHeader class="mb-2">{{ t('lendingShare.withheld') }}</SubHeader>
        <div class="flex flex-col gap-2" data-testid="lending-shares-withheld">
          <LendingShareRow
              v-for="detail in withheld"
              :key="detail.share.id"
              :detail="detail"
              :label="labelOf(detail)"
              :audience="audience"
              @edit="edit(detail)"
          />
        </div>
      </template>
    </AsyncSection>

    <LendingShareModal
        v-if="editing"
        v-model="editorOpen"
        :target="targetOf(editing)"
        :target-id="targetIdOf(editing)"
        :target-name="labelOf(editing)"
        :audience="audience"
        @saved="load"
    />
  </ViewContent>
</template>
