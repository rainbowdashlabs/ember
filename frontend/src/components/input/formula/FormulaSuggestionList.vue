/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {FormulaSuggestion} from './formulaSuggestions'

/**
 * The entries offered while a formula is typed, below the input: what each one puts in and what kind it is.
 * The input keeps the focus; an entry is picked by a click or by the keys the input handles.
 */
defineProps<{
  /** The id of the list, which the input points to as the list it controls; each entry adds its index. */
  id: string
  suggestions: readonly FormulaSuggestion[]
  /** The entry Enter or Tab would pick. */
  selected: number
}>()

const emit = defineEmits<{pick: [suggestion: FormulaSuggestion]}>()
</script>

<template>
  <ul v-show="suggestions.length > 0" :id="id" role="listbox" data-testid="formula-suggestions"
      class="absolute top-full right-0 left-0 z-20 mt-1 max-h-48 overflow-y-auto rounded-theme border border-(--border) bg-(--bg) shadow-lg">
    <li v-for="(suggestion, index) in suggestions" :id="`${id}-${index}`" :key="`${suggestion.insert}-${index}`" role="option"
        :aria-selected="index === selected">
      <button type="button" :class="index === selected ? 'bg-primary/10 text-primary' : 'hover:bg-(--bg-accent)/30'"
              class="flex w-full items-center justify-between gap-2 px-3 py-1.5 text-left text-sm"
              @mousedown.prevent="emit('pick', suggestion)">
        <span class="font-mono">{{ suggestion.shown }}</span>
        <span v-if="suggestion.hint" class="text-xs text-(--text-muted)">{{ suggestion.hint }}</span>
      </button>
    </li>
  </ul>
</template>
