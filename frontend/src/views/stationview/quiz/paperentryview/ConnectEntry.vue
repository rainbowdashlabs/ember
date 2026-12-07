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

/**
 * Every left entry as printed with the right entry it was joined to, picked from the right side as printed. A
 * left entry is named by its place among the question's left entries, which grading reads; distractors on the
 * left are left empty when nothing was joined to them.
 */
const props = defineProps<{
  body: SheetConnect
}>()

const written = defineModel<Written>({required: true})

const rightSide = computed<NumberOption[]>(() => props.body.right.map((entry, position) => ({value: position, label: entry.text})))

function join(place: number, position: number | null) {
  written.value = {...written.value, connections: withEntry(written.value.connections, String(place), position)}
}
</script>

<template>
  <div class="space-y-2">
    <EntryNumberRow v-for="entry in body.left" :key="entry.index" :label="entry.text" :options="rightSide"
                    :model-value="written.connections?.[String(entry.index)] ?? null"
                    @update:model-value="position => join(entry.index, position)"/>
  </div>
</template>
