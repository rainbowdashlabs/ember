/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, watch} from 'vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {StationPermission, type EventCategory} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {categoryChoice, fittingCategory} from './categoryChoice'

/**
 * The category an appointment or event group is filed under. Whoever edits every appointment picks any
 * category or none. A manager of categories is offered only theirs and no empty choice, and a category
 * they do not manage, as a template or a copied appointment brings it, is replaced by one of theirs.
 */
const props = defineProps<{
  categories: EventCategory[]
}>()

const categoryId = defineModel<string>({required: true})

const {hasPermission, managedEventCategoryIds} = useSession()

const choice = computed(() =>
    categoryChoice(props.categories, hasPermission(StationPermission.EVENT_EDIT), managedEventCategoryIds()))

watch([categoryId, choice], () => {
  const fitting = fittingCategory(categoryId.value, choice.value)
  if (fitting !== categoryId.value) categoryId.value = fitting
}, {immediate: true})
</script>

<template>
  <SelectInput v-model="categoryId" class="w-full" :required="choice.required">
    <option v-if="!choice.required" value="">-</option>
    <option v-for="cat in choice.categories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
  </SelectInput>
</template>
