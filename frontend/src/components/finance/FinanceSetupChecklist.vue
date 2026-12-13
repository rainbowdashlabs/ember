/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref, watch} from 'vue'
import {getFinanceChecklist} from '@/api/finance'
import {StationModule, StationPermission, type FinanceChecklist} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import FinanceChecklistCard from './FinanceChecklistCard.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import BareButton from '@/components/button/BareButton.vue'
import {useI18n} from 'vue-i18n'

/**
 * What the organisation still has to set up before its finances can be used: a holder with address and exemption
 * data, an account, a Kassenwart on every account, and somebody who may request reimbursements. Only finance
 * managers see it, and only while finance is on.
 *
 * <p>With `untilDone` the list disappears once every step is done, which is how the finance overview and the
 * dashboard show it. The finance setup page keeps it, shrunk to one green line that unfolds the list, and reads it
 * again whenever `refresh` changes; a step that opens again shows the whole list by itself.
 */
const props = defineProps<{
  untilDone?: boolean
  /** A count the page raises after each change, so the checklist reads the steps again. */
  refresh?: number
}>()

const {t} = useI18n()
const {hasPermission, isModuleEnabled, canManageMembers} = useSession()

const checklist = ref<FinanceChecklist | null>(null)
const unfolded = ref(false)

const manages = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const done = computed(() => !!checklist.value && Object.values(checklist.value).every(Boolean))

async function load() {
  if (!manages.value) return
  checklist.value = await getFinanceChecklist().catch(() => null)
}

onMounted(load)
watch(() => props.refresh, load)
</script>

<template>
  <template v-if="manages && checklist && !(props.untilDone && done)">
    <BareButton v-if="done" class="inline-flex items-center gap-2 text-sm text-success" :aria-expanded="unfolded"
                data-testid="finance-setup-done" @click="unfolded = !unfolded">
      <AppIcon :icon="['fas', 'circle-check']" class="h-4 w-4"/>
      {{ t('finance.checklist.done') }}
      <AppIcon :icon="['fas', unfolded ? 'chevron-up' : 'chevron-down']" class="h-3 w-3"/>
    </BareButton>
    <FinanceChecklistCard v-if="!done || unfolded" :checklist="checklist" :manages-members="canManageMembers()"/>
  </template>
</template>
