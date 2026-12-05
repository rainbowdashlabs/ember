/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import type {EventCategory} from '@/api/generated/schema'

/** The category of an appointment, as the appointment form and the creation wizard ask it. */
const categoryId = defineModel<string>({required: true})

defineProps<{
  categories: EventCategory[]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('events.category') }}</FieldLabel>
    <SelectInput v-model="categoryId" class="w-full" data-testid="event-category">
      <option value="">-</option>
      <option v-for="cat in categories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
    </SelectInput>
  </div>
</template>
