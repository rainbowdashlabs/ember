/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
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
  <section class="space-y-2" data-testid="finance-overview-dues">
    <SubHeader>{{ t('finance.overview.dues') }}</SubHeader>
    <NeutralContainer class="space-y-3">
      <MutedText tag="p" size="sm" data-testid="finance-overview-dues-sums">
        {{ t('finance.overview.duesSums', {count: dues.count, amount: formatCents(dues.leftCents)}) }}
      </MutedText>
      <ul class="divide-y divide-(--border)">
        <li v-for="entry in dues.first" :key="entry.id" class="flex flex-wrap items-center justify-between gap-2 py-2"
            :data-testid="`finance-overview-dues-${entry.id}`">
          <div class="min-w-0">
            <AppLink :href="`/station/finance/dues/${entry.planId}`" class="font-medium">
              {{ entry.memberName }}: {{ entry.planName }}
            </AppLink>
            <MutedText tag="p" size="sm">{{ t('finance.dues.dueOn', {date: formatDate(entry.dueOn)}) }}</MutedText>
          </div>
          <div class="flex items-center gap-2">
            <DuesStatusBadge :status="entry.status" :overdue="duesOverdue(entry, today)" :unregistered="entry.unregistered"/>
            <span class="font-mono">{{ formatCents(duesMissing(entry)) }}</span>
          </div>
        </li>
      </ul>
      <AppLink href="/station/finance/dues" data-testid="finance-overview-dues-all">
        {{ t('finance.overview.toDues') }}
      </AppLink>
    </NeutralContainer>
  </section>
</template>
