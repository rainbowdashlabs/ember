/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'

/** Picks the sheet of a spreadsheet an import reads. Shown only where there is more than one to pick. */
const sheet = defineModel<string>({required: true})

defineProps<{
  sheets: string[]
}>()

const {t} = useI18n()
</script>

<template>
  <div v-if="sheets.length > 1" class="flex items-center gap-2" data-testid="sheet-select">
    <FieldLabel hint>{{ t('csvImport.sheet') }}</FieldLabel>
    <SelectInput v-model="sheet" class="w-56">
      <option v-for="name in sheets" :key="name" :value="name">{{ name }}</option>
    </SelectInput>
  </div>
</template>
