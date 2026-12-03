/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import type {SheetMatching, Written} from '@/api/generated/schema'
import MatchingPicture from './MatchingPicture.vue'
import {withEntry, type NumberOption} from './paperEntry'

/** Every lettered picture as printed, with the term number written under it. */
const props = defineProps<{
  body: SheetMatching
}>()

const written = defineModel<Written>({required: true})

const terms = computed<NumberOption[]>(() => props.body.terms.map(term => ({value: term.number, label: `(${term.number}) ${term.text}`})))

function setTerm(itemId: string, number: number | null) {
  written.value = {...written.value, letters: withEntry(written.value.letters, itemId, number)}
}
</script>

<template>
  <div class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
    <MatchingPicture v-for="picture in body.pictures" :key="picture.itemId" :picture="picture" :terms="terms"
                     :model-value="written.letters?.[picture.itemId] ?? null"
                     @update:model-value="number => setTerm(picture.itemId, number)"/>
  </div>
</template>
