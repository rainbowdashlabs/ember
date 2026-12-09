/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import RowLink from '@/components/navigation/RowLink.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {useSidebarCounts} from '@/composables/useSidebarCounts'
import OwnDuesCard from '@/views/stationview/finance/overviewview/OwnDuesCard.vue'
import OwnReimbursementsCard from '@/views/stationview/finance/overviewview/OwnReimbursementsCard.vue'
import {useSession} from '@/composables/useSession'

/**
 * The finances on the dashboard: the reader's own dues and reimbursements from "Für mich", the same cards the
 * finance overview opens with, and above them what waits for them in the bookkeeping, the invoices to sort or pay soon and the reimbursements
 * to sort, approve or pay, each with its count and a link to its page. A count of nothing is left out.
 */
const {t} = useI18n()
const {counts} = useSidebarCounts()
const {stationTimezone} = useSession()

const todos = computed(() => [
  {key: 'invoices', count: counts.value.financeInvoices, to: '/station/finance/invoices', label: t('dashboard.finance.invoices')},
  {key: 'reimbursements', count: counts.value.financeReimbursements, to: '/station/finance/reimbursements', label: t('dashboard.finance.reimbursements')},
].filter(todo => todo.count > 0))
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="dashboard-finance">
    <SectionHeader>
      <font-awesome-icon :icon="['fas', 'coins']" class="mr-2"/>
      {{ t('dashboard.finance.title') }}
    </SectionHeader>
    <ul v-if="todos.length > 0" class="divide-y divide-(--border)">
      <li v-for="todo in todos" :key="todo.key" :data-testid="`dashboard-finance-${todo.key}`">
        <RowLink :to="todo.to" class="flex items-center justify-between gap-2 py-2">
          <span>{{ todo.label }}</span>
          <InfoBadge>{{ todo.count }}</InfoBadge>
        </RowLink>
      </li>
    </ul>
    <OwnDuesCard/>
    <OwnReimbursementsCard :timezone="stationTimezone"/>
  </NeutralContainer>
</template>
