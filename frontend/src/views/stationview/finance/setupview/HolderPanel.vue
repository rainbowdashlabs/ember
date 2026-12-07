/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import type {AccountSetup, FinanceHolder} from '@/api/generated/schema'
import {removeHolder} from '@/api/finance'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import HolderCard from './HolderCard.vue'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import HolderDialog from './HolderDialog.vue'

/**
 * The holders of the station's money: adding, changing and removing them. A holder that still has
 * accounts is refused removal by the server, which the panel shows.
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
    <FailureAlert :failure="failure"/>
    <EmptyState v-if="holders.length === 0" :message="t('finance.setup.holders.empty')"/>
    <HolderCard v-for="holder in holders" :key="holder.id" :holder="holder" :accounts="accountsOf(holder)" :today="today"
                @edit="openDialog(holder)" @remove="requestDelete(holder)"/>
    <HolderDialog v-model="dialogOpen" :holder="editing" :on-saved="onChanged"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.setup.holders.removeConfirm', {name: removing?.name ?? ''})"
                        confirm-test-id="finance-holder-remove-confirm" @confirm="confirmRemove"/>
  </div>
</template>
