/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import InventorySearchPicker from '@/components/input/search/InventorySearchPicker.vue'
import {fromMember, userTypesOf} from '@/components/input/select/memberOption'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import type { Inventory, InventorySize, ItemOwner } from '@/api/generated/schema'
import type { MemberLike } from '@/components/input/select/memberOption'
import ProcurementOwnerField from './ProcurementOwnerField.vue'

/**
 * What is being ordered, and for whom where there is a whom. A station may leave the member empty to
 * order for its storage. The default slot sits between the size and the notes, where an order for storage puts
 * its lines.
 *
 * <p>An association orders for its own store and hands out afterwards, so it is never asked who, and the
 * question is left out rather than shown with nobody in it.
 */
const memberId = defineModel<string>('memberId', {required: true})
const inventoryId = defineModel<string>('inventoryId', {required: true})
const sizeId = defineModel<string>('sizeId', {required: true})
const notes = defineModel<string>('notes', {required: true})
const owner = defineModel<ItemOwner | ''>('owner', {required: true})

const props = defineProps<{
  inventories: Inventory[]
  members: MemberLike[]
  availableSizes: InventorySize[]
  /** Whether the order is placed for a person, which a station's is and an association's is not. */
  forSomebody: boolean
  /** Whether the order is asked whose piece it brings, which a station's is and an association's is not. */
  asksOwner: boolean
  /** Whether the single size menu shows. An order for storage asks sizes per line in the default slot instead. */
  asksSize?: boolean
}>()

const emit = defineEmits<{
  (e: 'inventorySelected'): void
}>()

const { t } = useI18n()

/** The picker speaks in identifiers and the form it sits in speaks in strings, which is the one bridge. */
const pickedInventory = computed<number | null>({
  get: () => (inventoryId.value ? Number(inventoryId.value) : null),
  set: value => {
    inventoryId.value = value != null ? String(value) : ''
    emit('inventorySelected')
  },
})

/** The type of the chosen inventory, which decides whether the order is asked whose piece it brings. */
const pickedType = computed(() => props.inventories.find(candidate => candidate.id === pickedInventory.value)
    ?.inventoryType ?? null)

const options = computed(() => props.members.map(fromMember))
const userTypes = computed(() => userTypesOf(options.value))
</script>

<template>
  <div v-if="forSomebody" class="space-y-1">
    <FieldLabel>{{ t('procurement.member') }}</FieldLabel>
    <MemberSelectInput
        v-model="memberId"
        :members="options"
        :user-types="userTypes"
        :placeholder="t('procurement.selectMember')"
        :empty-label="t('procurement.forStorage')"
        clearable
    />
  </div>

  <div class="space-y-1">
    <FieldLabel>{{ t('procurement.inventory') }}</FieldLabel>
    <div data-testid="procurement-inventory">
      <InventorySearchPicker
          v-model="pickedInventory"
          :inventories="inventories"
          :placeholder="t('procurement.selectInventory')"
      />
    </div>
  </div>

  <ProcurementOwnerField v-if="asksOwner" v-model="owner" :inventory-type="pickedType"/>

  <div v-if="asksSize !== false && availableSizes.length > 0" class="space-y-1">
    <FieldLabel>{{ t('procurement.size') }}</FieldLabel>
    <SelectInput v-model="sizeId">
      <option value="">{{ t('procurement.noSize') }}</option>
      <option v-for="size in availableSizes" :key="size.id" :value="String(size.id)">{{ size.label }}</option>
    </SelectInput>
  </div>

  <slot/>

  <div class="space-y-1">
    <FieldLabel>{{ t('procurement.notes') }}</FieldLabel>
    <TextAreaInput v-model="notes" data-testid="procurement-notes"
                   :placeholder="t('procurement.notesPlaceholder')" />
  </div>
</template>
