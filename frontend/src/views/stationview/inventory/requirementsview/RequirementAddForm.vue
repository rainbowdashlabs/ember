/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import NumberInput from '@/components/input/number/NumberInput.vue'
import InventorySearchPicker from '@/components/input/search/InventorySearchPicker.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import type { Inventory, MemberGroup, StationGroupResponse } from '@/api/generated/schema'
import RequirementTargetFields from './RequirementTargetFields.vue'

const targetType = defineModel<'userType' | 'group'>('targetType', { default: 'userType' })
const userType = defineModel<string>('userType', { default: '' })
const groupId = defineModel<string>('groupId', { default: '' })
const inventoryId = defineModel<string>('inventoryId', { default: '' })
const quantity = defineModel<number>('quantity', { default: 1 })
const stationGroupId = defineModel<string>('stationGroupId', { default: '' })

/**
 * Who a requirement is about, for which inventory, and how many. The requirements page asks all three;
 * the creation wizard leaves out the inventory, which is the one being created.
 */
defineProps<{
  /** The inventories to choose from, or none where the inventory is already settled. */
  inventories?: Inventory[]
  allGroups: MemberGroup[]
  /**
   * The association's ways of filing its stations. Empty at a station, which writes requirements for
   * itself and has nothing to point them at.
   */
  stationGroups?: StationGroupResponse[]
}>()

const { t } = useI18n()

/** The picker speaks in identifiers and the form it sits in speaks in strings, which is the one bridge. */
const pickedInventory = computed<number | null>({
  get: () => (inventoryId.value ? Number(inventoryId.value) : null),
  set: value => {
    inventoryId.value = value != null ? String(value) : ''
  },
})
</script>

<template>
  <div class="space-y-4">
    <RequirementTargetFields
      v-model:target-type="targetType"
      v-model:user-type="userType"
      v-model:group-id="groupId"
      v-model:station-group-id="stationGroupId"
      :all-groups="allGroups"
      :station-groups="stationGroups"
    />

    <div v-if="inventories" class="space-y-1">
      <FieldLabel>{{ t('inventory.requirements.inventory') }}</FieldLabel>
      <div data-testid="requirement-inventory">
        <InventorySearchPicker
            v-model="pickedInventory"
            :inventories="inventories"
            :placeholder="t('inventory.requirements.selectInventory')"
        />
      </div>
    </div>

    <div class="space-y-1">
      <FieldLabel>{{ t('inventory.requirements.quantity') }}</FieldLabel>
      <NumberInput v-model="quantity" :min="1" />
    </div>
  </div>
</template>
