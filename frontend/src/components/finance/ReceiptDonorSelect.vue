/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceReceiptDonor} from '@/api/generated/schema'
import {listReceiptGuardians} from '@/api/finance'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'

/**
 * Picks who a donation receipt names as donor: the member who donated, or one of their guardians, who usually
 * paid the dues of a child. Shows nothing for a member nobody looks after.
 */
const guardianId = defineModel<number | null>({required: true})

const props = defineProps<{
  /** The member who donated. */
  memberId: number
  /** Their name, offered as the first choice. */
  memberName: string
}>()

const {t} = useI18n()
const guardians = ref<FinanceReceiptDonor[]>([])

const value = computed({
  get: () => guardianId.value,
  set: (picked: string | number | null | undefined) => { guardianId.value = picked === null || picked === undefined || picked === '' ? null : Number(picked) },
})

watch(() => props.memberId, async memberId => {
  guardianId.value = null
  guardians.value = []
  const found = await listReceiptGuardians(memberId).catch(() => [])
  if (props.memberId === memberId) guardians.value = found
}, {immediate: true})
</script>

<template>
  <LabelledField v-if="guardians.length > 0" :label="t('finance.documents.donor')" :help="t('finance.documents.donorHelp')" hint>
    <SelectInput v-model="value" data-testid="finance-document-donor">
      <option :value="null">{{ memberName }}</option>
      <option v-for="guardian in guardians" :key="guardian.memberId" :value="guardian.memberId">{{ guardian.name }}</option>
    </SelectInput>
  </LabelledField>
</template>
