/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useId } from 'vue'
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MemberRuleFilter from '@/components/memberrules/MemberRuleFilter.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import type { DataTableApi } from '@/composables/useDataTable'
import type { RuleFilter } from '@/components/memberrules/useRuleFilter'
import type { MemberWithName } from '@/api/generated/schema'

const { t } = useI18n()

const showEmpty = defineModel<boolean>('showEmpty', { required: true })
const showName = defineModel<boolean>('showName', { required: true })
const showInternalId = defineModel<boolean>('showInternalId', { required: true })
const showSize = defineModel<boolean>('showSize', { required: true })

defineProps<{
  /** The rule the list is filtered by, built the same way as the rule of a group or tag. */
  ruleFilter: RuleFilter
  /** The table whose columns, one per inventory, the list offers to show. */
  table: DataTableApi<MemberWithName>
}>()

const showEmptyLabelId = useId()
</script>

<template>
  <NeutralContainer class="flex flex-wrap items-center gap-4">
    <MemberRuleFilter :filter="ruleFilter" class="w-full"/>
    <div class="flex items-center gap-2">
      <span :id="showEmptyLabelId" class="text-sm font-medium">{{ t('inventoryMembers.showEmpty') }}</span>
      <ToggleInput v-model="showEmpty" :aria-labelledby="showEmptyLabelId" />
    </div>
    <TableColumnPicker :table="table"/>
  </NeutralContainer>

  <NeutralContainer class="space-y-2">
    <p class="text-sm font-medium">{{ t('inventoryMembers.displayOptions') }}</p>
    <div class="flex flex-wrap gap-4">
      <FieldLabel inline class="cursor-pointer">
        <CheckboxInput v-model="showName" />
        {{ t('inventoryMembers.optName') }}
      </FieldLabel>
      <FieldLabel inline class="cursor-pointer">
        <CheckboxInput v-model="showInternalId" />
        {{ t('inventoryMembers.optInternalId') }}
      </FieldLabel>
      <FieldLabel inline class="cursor-pointer">
        <CheckboxInput v-model="showSize" />
        {{ t('inventoryMembers.optSize') }}
      </FieldLabel>
    </div>
  </NeutralContainer>
</template>
