/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import OverviewList from '@/components/finance/OverviewList.vue'
import DuesStatusBadge from '@/components/finance/DuesStatusBadge.vue'
import {duesMissing, duesOverdue} from '@/components/finance/dues'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'
import type {FinanceOverviewDues} from '@/api/generated/schema'

/**
 * The dues not yet paid under the plans whose accounts the reader reads: how many, what is still owed on them
 * together, and the ones due first, each a link to its plan.
 */
defineProps<{
  dues: FinanceOverviewDues
  /** The station's day, to mark dues past their due date. */
  today: string
}>()

const {t} = useI18n()
</script>

<template>
  <OverviewList :title="t('finance.overview.dues')" test-id="finance-overview-dues"
                :summary="t('finance.overview.duesSums', {count: dues.count, amount: formatCents(dues.leftCents)})"
                :items="dues.first" :item-key="entry => entry.id" :href="entry => `/station/finance/dues/${entry.planId}`"
                :row-test-id="entry => `finance-overview-dues-${entry.id}`"
                all-href="/station/finance/dues" :all-label="t('finance.overview.toDues')">
    <template #title="{item}">{{ item.memberName }}: {{ item.planName }}</template>
    <template #subline="{item}">{{ t('finance.dues.dueOn', {date: formatDate(item.dueOn)}) }}</template>
    <template #trailing="{item}">
      <DuesStatusBadge :status="item.status" :overdue="duesOverdue(item, today)" :unregistered="item.unregistered"/>
      <span class="font-mono">{{ formatCents(duesMissing(item)) }}</span>
    </template>
  </OverviewList>
</template>
