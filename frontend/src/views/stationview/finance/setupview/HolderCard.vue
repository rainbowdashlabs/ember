/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import BaseBadge from '@/components/badge/BaseBadge.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import {ChangeSubject, type FinanceHolder} from '@/api/generated/schema'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import {exemptionAge} from './holderDraft'

/**
 * One holder as its setup lists it: name, address and tax number, how many accounts belong to it, and
 * whether its details are enough for donation receipts. A notice in the last half year of its years shows a warning
 * badge, one past them an error badge, since it carries no receipts any more: five years, three for a finding under
 * § 60a AO, counted to the station's today. A holder liable to VAT carries a badge for it. Where the reader reads
 * everything the holder holds, its year reports of the given years are offered.
 */
const props = defineProps<{
  holder: FinanceHolder
  /** How many accounts belong to the holder. */
  accounts: number
  /** Today at the station as an ISO date, which the age of the notice is judged on. */
  today: string
  /** The financial years whose report the reader may draw, none where they do not read everything the holder holds. */
  reportYears?: readonly number[]
}>()

const emit = defineEmits<{
  edit: []
  remove: []
  report: [year: number]
}>()

const {t} = useI18n()
const age = computed(() => exemptionAge(props.holder.exemptionNoticeDate, props.holder.exemptionKind, props.today))
</script>

<template>
  <NeutralContainer class="flex items-start justify-between gap-3" :data-testid="`finance-holder-${holder.id}`">
    <div class="min-w-0 space-y-1">
      <div class="flex flex-wrap items-center gap-2">
        <span class="font-semibold">{{ holder.name }}</span>
        <SuccessBadge v-if="age === 'current'">{{ t('finance.setup.holders.donationReceipts') }}</SuccessBadge>
        <BaseBadge v-else-if="age === 'expiring'" bg-class="bg-warning/70" :data-testid="`finance-holder-expiring-${holder.id}`">
          {{ t('finance.setup.holders.exemptionExpiring') }}
        </BaseBadge>
        <ErrorBadge v-else-if="age === 'expired'" :data-testid="`finance-holder-expired-${holder.id}`">
          {{ t('finance.setup.holders.exemptionExpired') }}
        </ErrorBadge>
        <InfoBadge v-if="holder.vatLiable" :data-testid="`finance-holder-vat-liable-${holder.id}`">{{ t('finance.holder.vatLiable') }}</InfoBadge>
      </div>
      <MutedText v-if="holder.address" tag="p" size="sm" class="whitespace-pre-line">{{ holder.address }}</MutedText>
      <MutedText v-if="holder.taxNumber" tag="p" size="sm">{{ t('finance.setup.holders.taxNumberLine', {number: holder.taxNumber}) }}</MutedText>
      <MutedText tag="p" size="sm">{{ t('finance.setup.holders.accountCount', {count: accounts}) }}</MutedText>
    </div>
    <div class="flex shrink-0 items-center gap-1">
      <ActionsMenu v-if="reportYears && reportYears.length > 0" :icon="['fas', 'file-lines']" :label="t('finance.yearClose.holderReports')"
                   :test-id="`finance-holder-reports-${holder.id}`">
        <DropdownMenuItem v-for="year in reportYears" :key="year" :icon="['fas', 'file-pdf']" :data-testid="`finance-holder-report-${holder.id}-${year}`"
                          @click="emit('report', year)">
          {{ t('finance.yearClose.holderReportYear', {year}) }}
        </DropdownMenuItem>
      </ActionsMenu>
      <ChangeHistory :subject="ChangeSubject.HOLDER" :subject-id="holder.id"/>
      <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-holder-edit-${holder.id}`" @click="emit('edit')"/>
      <DeleteButton :label="t('common.delete')" :data-testid="`finance-holder-remove-${holder.id}`" @click="emit('remove')"/>
    </div>
  </NeutralContainer>
</template>
