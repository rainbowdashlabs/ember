/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RouteLocationRaw} from 'vue-router'
import InfoContainer from '@/components/container/InfoContainer.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import type {FinanceChecklist} from '@/api/generated/schema'

/**
 * The steps of the finance setup with a mark each: done or still open. Every step links to where it is done, the
 * holders and accounts of the finance setup or the permissions of the member types. A reader who cannot manage
 * members sees the last step without its link, since that page would turn them away.
 */
const props = defineProps<{
  checklist: FinanceChecklist
  /** Whether the reader may open the permissions of the member types. */
  managesMembers: boolean
}>()

const {t} = useI18n()

const STEPS: {key: keyof FinanceChecklist, to: RouteLocationRaw}[] = [
  {key: 'holder', to: {name: 'finance-setup', hash: '#holders'}},
  {key: 'account', to: {name: 'finance-setup', hash: '#accounts'}},
  {key: 'bookkeepers', to: {name: 'finance-setup', hash: '#accounts'}},
  {key: 'reimburse', to: {name: 'members-type-permissions'}},
]

function pageOf(step: {key: keyof FinanceChecklist, to: RouteLocationRaw}): RouteLocationRaw | null {
  return step.key === 'reimburse' && !props.managesMembers ? null : step.to
}

const done = computed(() => STEPS.every(step => props.checklist[step.key]))
</script>

<template>
  <InfoContainer class="space-y-3" data-testid="finance-setup-checklist">
    <div class="flex items-center gap-3 flex-wrap">
      <SectionHeader>{{ t('finance.checklist.title') }}</SectionHeader>
      <span class="text-xs text-(--text-muted) flex-1">
        {{ done ? t('finance.checklist.done') : t('finance.checklist.hint') }}
      </span>
    </div>
    <div class="grid grid-cols-1 sm:grid-cols-2 gap-1">
      <template v-for="step in STEPS" :key="step.key">
        <DropdownMenuItem v-if="pageOf(step)" :to="pageOf(step)" :data-step="step.key" :data-done="checklist[step.key]">
          <span :class="checklist[step.key] ? 'text-(--color-success)' : 'text-(--text-muted)'">
            {{ checklist[step.key] ? '✓' : '○' }}
          </span>
          <span class="flex-1">{{ t(`finance.checklist.${step.key}`) }}</span>
        </DropdownMenuItem>
        <div v-else class="flex items-center gap-2 px-4 py-2 text-sm" :data-step="step.key" :data-done="checklist[step.key]">
          <span :class="checklist[step.key] ? 'text-(--color-success)' : 'text-(--text-muted)'">
            {{ checklist[step.key] ? '✓' : '○' }}
          </span>
          <span class="flex-1">{{ t(`finance.checklist.${step.key}`) }}</span>
        </div>
      </template>
    </div>
  </InfoContainer>
</template>
