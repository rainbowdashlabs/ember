/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import type {SheetOrdering, Written} from '@/api/generated/schema'
import EntryNumberRow from './EntryNumberRow.vue'
import {numberOptions, withEntry} from './paperEntry'

/** The steps in the order the sheet printed them, each with the number written beside it. */
const props = defineProps<{
  body: SheetOrdering
}>()

const written = defineModel<Written>({required: true})

const numbers = computed(() => numberOptions(props.body.items.length))

function number(position: number, value: number | null) {
  written.value = {...written.value, order: withEntry(written.value.order, String(position), value)}
}
</script>

<template>
  <div class="space-y-2">
    <EntryNumberRow v-for="(item, position) in body.items" :key="position" :label="item" :options="numbers"
                    :model-value="written.order?.[String(position)] ?? null"
                    @update:model-value="value => number(position, value)"/>
  </div>
</template>
