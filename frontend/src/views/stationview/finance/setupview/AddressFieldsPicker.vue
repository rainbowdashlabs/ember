/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import DragList from '@/components/input/DragList.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {ProfileField} from '@/api/generated/schema'
import {moveWithin} from '@/util/reorder'
import AddressFieldRow from './AddressFieldRow.vue'

/**
 * Picks the profile fields a member's postal address is read from, in the order its lines are printed on the donation
 * receipts members draw themselves: one field for the whole address, or street, postal code and city as fields of
 * their own. Only the station's text fields the members fill in themselves are offered. A field picked here that is
 * no longer offered still shows under its number, marked as no longer available, so the reader sees it and takes it
 * out.
 */
const fieldIds = defineModel<number[]>({required: true})

const props = defineProps<{
  /** The station's text fields, the ones that can hold a line of the address. */
  fields: readonly Pick<ProfileField, 'id' | 'name'>[]
}>()

const {t} = useI18n()

const picked = computed(() => fieldIds.value.map(id => {
  const field = props.fields.find(offered => offered.id === id)
  return {id, name: field?.name ?? `#${id}`, gone: field === undefined}
}))
const remaining = computed(() => props.fields.filter(field => !fieldIds.value.includes(field.id)))

const adding = computed({
  get: () => null,
  set: (value: string | number | null | undefined) => {
    const id = Number(value)
    if (value !== null && value !== '' && Number.isInteger(id)) fieldIds.value = [...fieldIds.value, id]
  },
})

function reorder(from: number, to: number) {
  fieldIds.value = moveWithin(fieldIds.value, from, to)
}

function remove(index: number) {
  fieldIds.value = fieldIds.value.filter((_, at) => at !== index)
}
</script>

<template>
  <LabelledField help-as-hint :label="t('finance.settings.addressFields')" :help="t('finance.settings.addressFieldsHelp')">
    <div class="space-y-2" data-testid="finance-address-fields">
      <MutedText v-if="fields.length === 0" tag="p" size="sm" data-testid="finance-address-fields-none">{{ t('finance.settings.noTextFields') }}</MutedText>
      <MutedText v-else-if="picked.length === 0" tag="p" size="sm">{{ t('finance.settings.noAddressFields') }}</MutedText>
      <DragList :items="picked" :key-fn="field => field.id" class="space-y-1" @reorder="reorder">
        <template #default="{item, index}">
          <AddressFieldRow :name="item.name" :index="index" :gone="item.gone" @remove="remove(index)"/>
        </template>
      </DragList>
      <SelectInput v-if="remaining.length > 0" v-model="adding" class="w-full sm:w-auto" data-testid="finance-address-field-add">
        <option :value="null" disabled>{{ t('finance.settings.addressFieldAdd') }}</option>
        <option v-for="field in remaining" :key="field.id" :value="field.id">{{ field.name }}</option>
      </SelectInput>
    </div>
  </LabelledField>
</template>
