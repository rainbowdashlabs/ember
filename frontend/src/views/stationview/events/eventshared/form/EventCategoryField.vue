/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import CategorySelect from '../CategorySelect.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import type {EventCategory} from '@/api/generated/schema'

/**
 * The category of an appointment, as the appointment form and the creation wizard ask it. The choice offers what
 * the reader may file under: every category, or for a category manager only those they manage.
 */
const categoryId = defineModel<string>({required: true})

defineProps<{
  categories: EventCategory[]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('events.category') }}</FieldLabel>
    <CategorySelect v-model="categoryId" :categories="categories" data-testid="event-category-select"/>
  </div>
</template>
