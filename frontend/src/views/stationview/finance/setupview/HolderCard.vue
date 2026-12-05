/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import type {FinanceHolder} from '@/api/generated/schema'

/**
 * One holder as its setup lists it: name, address and tax number, how many accounts belong to it, and
 * whether its details are enough for donation receipts.
 */
defineProps<{
  holder: FinanceHolder
  /** How many accounts belong to the holder. */
  accounts: number
}>()

const emit = defineEmits<{
  edit: []
  remove: []
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="flex items-start justify-between gap-3" :data-testid="`finance-holder-${holder.id}`">
    <div class="min-w-0 space-y-1">
      <div class="flex flex-wrap items-center gap-2">
        <span class="font-semibold">{{ holder.name }}</span>
        <SuccessBadge v-if="holder.exemptionNoticeDate">{{ t('finance.setup.holders.donationReceipts') }}</SuccessBadge>
      </div>
      <MutedText v-if="holder.address" tag="p" size="sm" class="whitespace-pre-line">{{ holder.address }}</MutedText>
      <MutedText v-if="holder.taxNumber" tag="p" size="sm">{{ t('finance.setup.holders.taxNumberLine', {number: holder.taxNumber}) }}</MutedText>
      <MutedText tag="p" size="sm">{{ t('finance.setup.holders.accountCount', {count: accounts}) }}</MutedText>
    </div>
    <div class="flex shrink-0 items-center gap-1">
      <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-holder-edit-${holder.id}`" @click="emit('edit')"/>
      <DeleteButton :label="t('common.delete')" :data-testid="`finance-holder-remove-${holder.id}`" @click="emit('remove')"/>
    </div>
  </NeutralContainer>
</template>
