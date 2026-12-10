/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'

/**
 * The caregiver key a report can be billed with: who counts as a child, how many children one caregiver stands
 * for, how many caregivers the first group of children bills, and whether each session names the children present. The audience chosen above counts as the caregivers.
 */
const {t} = useI18n()

interface Option {
  value: string
  label: string
}

const billing = defineModel<boolean>('billing', {required: true})
const childTypes = defineModel<string[]>('childTypes', {required: true})
const childGroupIds = defineModel<string[]>('childGroupIds', {required: true})
const childrenPerCaregiver = defineModel<number>('childrenPerCaregiver', {required: true})
const firstGroupCaregivers = defineModel<number>('firstGroupCaregivers', {required: true})
const participants = defineModel<boolean>('participants', {required: true})

defineProps<{
  userTypeOptions: Option[]
  groupOptions: Option[]
}>()
</script>

<template>
  <div class="space-y-3" data-testid="attendance-report-billing">
    <ToggleSetting v-model="billing" :label="t('attendanceReport.billing.enable')"/>
    <template v-if="billing">
      <MutedText tag="p" size="sm">{{ t('attendanceReport.billing.hint') }}</MutedText>
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
        <div class="space-y-1">
          <FieldLabel>{{ t('attendanceReport.billing.childTypes') }}</FieldLabel>
          <MultiSelectDropdown
              v-model="childTypes"
              data-testid="attendance-report-child-types"
              :options="userTypeOptions"
              :placeholder="t('attendanceReport.selectUserTypes')"
          />
        </div>
        <div class="space-y-1">
          <FieldLabel>{{ t('attendanceReport.billing.childGroups') }}</FieldLabel>
          <MultiSelectDropdown
              v-model="childGroupIds"
              data-testid="attendance-report-child-groups"
              :options="groupOptions"
              :placeholder="t('attendanceReport.selectGroups')"
          />
        </div>
        <div class="space-y-1">
          <FieldLabel>{{ t('attendanceReport.billing.childrenPerCaregiver') }}</FieldLabel>
          <NumberInput v-model="childrenPerCaregiver" min="1" class="w-24" data-testid="attendance-report-children-per-caregiver"/>
        </div>
        <div class="space-y-1">
          <FieldLabel>{{ t('attendanceReport.billing.firstGroupCaregivers') }}</FieldLabel>
          <NumberInput v-model="firstGroupCaregivers" min="1" class="w-24" data-testid="attendance-report-first-group-caregivers"/>
        </div>
      </div>
      <ToggleSetting v-model="participants" :label="t('attendanceReport.billing.participants')"/>
    </template>
  </div>
</template>
