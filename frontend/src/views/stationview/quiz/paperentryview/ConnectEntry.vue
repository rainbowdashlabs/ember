/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import type {SheetConnect, Written} from '@/api/generated/schema'
import EntryNumberRow from './EntryNumberRow.vue'
import {withEntry, type NumberOption} from './paperEntry'

/** Every left-hand item with the right-hand item it was joined to, picked from the right side as printed. */
const props = defineProps<{
  body: SheetConnect
}>()

const written = defineModel<Written>({required: true})

const rightSide = computed<NumberOption[]>(() => props.body.pairs.map((pair, position) => ({value: position, label: pair.right})))

function join(left: string, position: number | null) {
  written.value = {...written.value, connections: withEntry(written.value.connections, left, position)}
}
</script>

<template>
  <div class="space-y-2">
    <EntryNumberRow v-for="pair in body.pairs" :key="pair.left" :label="pair.left" :options="rightSide"
                    :model-value="written.connections?.[pair.left] ?? null"
                    @update:model-value="position => join(pair.left, position)"/>
  </div>
</template>
