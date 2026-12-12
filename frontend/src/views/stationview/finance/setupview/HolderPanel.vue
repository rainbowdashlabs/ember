/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import type {AccountSetup, FinanceHolder, ReportableHolder} from '@/api/generated/schema'
import {getFinanceSettings, listReportableHolders, removeHolder} from '@/api/finance'
import {useHolderReport} from '@/components/finance/useHolderReport'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import HolderCard from './HolderCard.vue'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import HolderDialog from './HolderDialog.vue'

/**
 * The holders of the station's money: adding, changing and removing them. A holder that still has
 * accounts is refused removal by the server, which the panel shows. The year report of a holder, for the current and
 * the last financial year, is offered where the reader reads everything the holder holds; which holders those are is
 * read again whenever the holders are.
 */
const props = defineProps<{
  holders: FinanceHolder[]
  accounts: AccountSetup[]
  onChanged: () => Promise<void> | void
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const dialogOpen = ref(false)
const reportable = ref<ReportableHolder[]>([])
const reportYears = ref<number[]>([])
const holderReport = useHolderReport()

onMounted(async () => {
  const settings = await getFinanceSettings().catch(() => null)
  reportYears.value = settings ? [settings.currentYear, settings.currentYear - 1] : []
})

watch(() => props.holders, async () => {
  reportable.value = await listReportableHolders().catch(() => [])
}, {immediate: true})

/** The years whose report of a holder the reader may draw, none for a holder they do not read whole. */
function yearsOf(holder: FinanceHolder): number[] {
  return reportable.value.some(entry => entry.id === holder.id) ? reportYears.value : []
}

function report(holder: FinanceHolder, year: number) {
  void holderReport.run({id: holder.id, name: holder.name}, year)
}
const editing = ref<FinanceHolder | null>(null)

function openDialog(holder: FinanceHolder | null) {
  editing.value = holder
  dialogOpen.value = true
}

function accountsOf(holder: FinanceHolder): number {
  return props.accounts.filter(setup => setup.account.holderId === holder.id).length
}

const {show: removeOpen, target: removing, requestDelete, confirm: confirmRemove, failure} = useConfirmDelete<FinanceHolder>({
  onDelete: holder => removeHolder(holder.id),
  onSuccess: () => props.onChanged(),
})
</script>

<template>
  <div class="space-y-4">
    <PrimaryButton :icon="['fas', 'plus']" data-testid="finance-holder-create" @click="openDialog(null)">
      {{ t('finance.setup.holders.create') }}
    </PrimaryButton>
    <FailureAlert :failure="failure ?? holderReport.failure.value"/>
    <EmptyState v-if="holders.length === 0" :message="t('finance.setup.holders.empty')"/>
    <HolderCard v-for="holder in holders" :key="holder.id" :holder="holder" :accounts="accountsOf(holder)" :today="today"
                :report-years="yearsOf(holder)" @edit="openDialog(holder)" @remove="requestDelete(holder)" @report="year => report(holder, year)"/>
    <HolderDialog v-model="dialogOpen" :holder="editing" :on-saved="onChanged"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.setup.holders.removeConfirm', {name: removing?.name ?? ''})"
                        confirm-test-id="finance-holder-remove-confirm" @confirm="confirmRemove"/>
  </div>
</template>
