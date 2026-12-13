/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import { useI18n } from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import DataTable from '@/components/table/DataTable.vue'
import Th from '@/components/table/Th.vue'
import Td from '@/components/table/Td.vue'
import TRow from '@/components/table/TRow.vue'
import type { LentOutItem } from '@/api/generated/schema'
import { formatDate } from '@/util/format'
import {computed} from 'vue'
import {lentOutLoans} from './lentOutLoans'

const routes = useInventoryRoutes()

/**
 * The loans an inventory is out on, one row each with whom it is lent to, how many of it, until when and how far the
 * loan has come, and a link to the loan. The heading counts the loans.
 */
const props = defineProps<{
  lentOutItems: LentOutItem[]
}>()

const { t } = useI18n()

const loans = computed(() => lentOutLoans(props.lentOutItems))
</script>

<template>
  <template v-if="props.lentOutItems.length > 0">
    <SubHeader>
      <font-awesome-icon :icon="['fas', 'arrow-right-arrow-left']" class="mr-2" />
      {{ t('inventory.detail.lentOut') }} ({{ loans.length }})
    </SubHeader>
    <DataTable>
      <template #head>
        <Th>{{ t('inventory.detail.lentToStation') }}</Th>
        <Th align="center">{{ t('inventory.detail.lentQuantity') }}</Th>
        <Th>{{ t('inventory.detail.lentUntil') }}</Th>
        <Th>{{ t('inventory.detail.lentStatus') }}</Th>
        <th class="px-3 py-2"/>
      </template>
      <TRow v-for="loan in loans" :key="loan.requestId" data-testid="inventory-lent-loan">
        <Td class="font-medium">{{ loan.borrower }}</Td>
        <Td align="center">{{ loan.quantity }}</Td>
        <Td>{{ formatDate(loan.dateTo) }}</Td>
        <Td>
          <InfoBadge>{{ loan.status === 'LENT' ? t('inventory.detail.statusLent') : t('inventory.detail.statusApproved') }}</InfoBadge>
        </Td>
        <Td align="right">
          <router-link v-if="routes.lendingRequest" :to="{ name: routes.lendingRequest, params: { id: loan.requestId } }">
            <SecondaryButton :icon="['fas', 'eye']">
              {{ t('inventory.detail.viewRequest') }}
            </SecondaryButton>
          </router-link>
        </Td>
      </TRow>
    </DataTable>
  </template>
</template>
