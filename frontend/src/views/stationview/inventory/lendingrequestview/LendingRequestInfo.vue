/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import {BorrowerKind, type LendingRequestDetail} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

defineProps<{
  detail: LendingRequestDetail
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="mb-4">
    <div class="grid grid-cols-1 sm:grid-cols-2 gap-2 text-sm">
      <div v-if="detail.request.request.borrowerKind === BorrowerKind.STATION">
        <span class="font-medium">{{ t('lending.requestingStation') }}:</span> {{ detail.request.requestingStationName }}
      </div>
      <div v-else data-testid="lending-borrower">
        <span class="font-medium">{{ t('lending.borrower') }}:</span> {{ detail.request.request.borrowerName || '-' }}
      </div>
      <div><span class="font-medium">{{ t('lending.owningStation') }}:</span> {{ detail.request.owningStationName }}</div>
      <div><span class="font-medium">{{ t('lending.dateFrom') }}:</span> {{ formatDate(detail.request.request.requestedDateFrom) || '-' }}</div>
      <div><span class="font-medium">{{ t('lending.dateTo') }}:</span> {{ formatDate(detail.request.request.requestedDateTo) }}</div>
    </div>
  </NeutralContainer>
</template>
