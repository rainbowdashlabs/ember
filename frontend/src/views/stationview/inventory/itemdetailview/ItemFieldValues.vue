/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {inventoryFields} from '@/api'
import {fieldBooleanLabels} from '@/api/inventoryFields'
import {FieldType, type InventoryFieldDefinition, type InventoryItem} from '@/api/generated/schema'
import QuestionValueDisplay from '@/components/display/QuestionValueDisplay.vue'
import ItemFact from './ItemFact.vue'
import {storedFieldValues} from '../detailview/itemMetadata'

/**
 * The custom field values of one piece, label and value per field that describes it.
 *
 * <p>The fields come from the backend with the three levels already settled, so the inventory's, the
 * kind's and the piece's own fields read here as on the piece's form. A field without a value shows
 * nothing, and a value left behind by a kind the piece no longer has stays off as it does there.
 */
const props = defineProps<{
  item: InventoryItem
}>()

const {t} = useI18n()
const defs = ref<InventoryFieldDefinition[]>([])

/** Reads the fields of the piece. A failure leaves the section away rather than the page. */
async function load() {
  try {
    defs.value = await inventoryFields.listItemFields(props.item.id)
  } catch {
    defs.value = []
  }
}

watch(() => props.item, load, {immediate: true})

/** One shown value: what is written for it and how the shared value display draws it. */
interface ShownValue {
  def: InventoryFieldDefinition
  value: unknown
  fieldType: FieldType
}

/**
 * The values to show, in the fields' order. A choice is written by the label of its option, a number
 * with its unit behind it, and a yes or no with the words the field defines.
 */
const shown = computed<ShownValue[]>(() => {
  const stored = storedFieldValues(props.item.metadata)
  const values: ShownValue[] = []
  for (const def of defs.value) {
    const value = stored[def.key]
    if (value == null || value === '') continue
    const config = def.config
    if (config.kind === 'CHOICE') {
      const label = config.options.find(option => option.value === value)?.label ?? String(value)
      values.push({def, value: label, fieldType: FieldType.TEXT})
    } else if (config.kind === 'NUMBER' && config.unit) {
      values.push({def, value: `${value} ${config.unit}`, fieldType: FieldType.TEXT})
    } else {
      values.push({def, value, fieldType: def.fieldType})
    }
  }
  return values
})

/** The words for a yes and a no: the field's own, or the station's where it keeps the starting ones. */
function booleanLabels(def: InventoryFieldDefinition): {yes: string, no: string} {
  return fieldBooleanLabels(def.config, t)
}
</script>

<template>
  <div v-if="shown.length > 0" class="grid grid-cols-2 sm:grid-cols-4 gap-4 text-sm" data-testid="item-field-values">
    <ItemFact v-for="entry in shown" :key="entry.def.key" :label="entry.def.label">
      <span>
        <QuestionValueDisplay
            :value="entry.value"
            :field-type="entry.fieldType"
            :yes-label="booleanLabels(entry.def).yes"
            :no-label="booleanLabels(entry.def).no"
        />
      </span>
    </ItemFact>
  </div>
</template>
