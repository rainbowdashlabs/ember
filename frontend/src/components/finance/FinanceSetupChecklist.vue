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

/**
 * What the organisation still has to set up before its finances can be used: a holder with address and exemption
 * data, an account, a Kassenwart on every account, and somebody who may request reimbursements. Only finance
 * managers see it, and only while finance is on.
 *
 * <p>With `untilDone` the list disappears once every step is done, which is how the finance overview and the
 * dashboard show it; the finance setup page keeps it, and reads it again whenever `refresh` changes.
 */
const props = defineProps<{
  untilDone?: boolean
  /** A count the page raises after each change, so the checklist reads the steps again. */
  refresh?: number
}>()

const {hasPermission, isModuleEnabled, canManageMembers} = useSession()

const checklist = ref<FinanceChecklist | null>(null)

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
  <FinanceChecklistCard v-if="manages && checklist && !(props.untilDone && done)" :checklist="checklist"
                       :manages-members="canManageMembers()"/>
</template>
