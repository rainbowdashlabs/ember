/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {InventoryType} from '@/api/generated/schema'

/**
 * Who owns the pieces of an inventory: the station, its sponsor, or some of each.
 *
 * <p>Creating, editing and the creation wizard all mount this one field, so the three choices and
 * their names are written down once. What the choice means at that place goes below it as the hint.
 */
const type = defineModel<InventoryType>({required: true})

defineProps<{
  hint: string
}>()

const {t} = useI18n()

const owners = [InventoryType.INTERNAL, InventoryType.EXTERNAL, InventoryType.MIXED]
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('inventory.manage.typeLabel') }}</FieldLabel>
    <SelectInput v-model="type" data-testid="inventory-owner">
      <option v-for="owner in owners" :key="owner" :value="owner">{{ t(`inventory.manage.type.${owner}`) }}</option>
    </SelectInput>
    <p class="text-xs text-(--text-muted)">{{ hint }}</p>
  </div>
</template>
