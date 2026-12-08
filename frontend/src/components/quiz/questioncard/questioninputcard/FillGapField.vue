/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import IconButton from '@/components/button/IconButton.vue'
import BareButton from '@/components/button/BareButton.vue'
import Popover from '@/components/feedback/Popover.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'

/**
 * One gap of a gap question, drawn as a line in the text. Where the question offers a word list, the line
 * opens a slim list of the words, with every word another gap already holds struck through; otherwise it
 * is a narrow text field. A filled gap carries a small cross after it that empties it again.
 */
const props = defineProps<{
  /** The gap's place in the text, counted from one. */
  number: number
  value: string
  words: string[]
  /** Per word of the list, whether a gap already holds it. */
  used: boolean[]
  disabled: boolean
}>()

const emit = defineEmits<{
  choose: [value: string]
}>()

const { t } = useI18n()

function placedElsewhere(word: string, index: number): boolean {
  return props.used[index] === true && props.value !== word
}
</script>

<template>
  <span class="inline-flex items-baseline gap-0.5 align-baseline">
    <Popover
      v-if="words.length > 0"
      :label="t('quiz.attempt.fillGapPlaceholder', { n: number })"
      align="start"
      panel-class="min-w-32 py-1"
      class="inline-block"
    >
      <template #trigger="{ toggle, triggerAttrs }">
        <BareButton
          v-bind="triggerAttrs"
          :disabled="disabled"
          :aria-label="t('quiz.attempt.fillGapPlaceholder', { n: number })"
          class="min-w-16 border-b-2 border-dashed px-1 text-center leading-tight"
          :class="value ? 'border-primary font-medium' : 'border-(--border) text-(--text-muted)'"
          data-testid="fill-gap-select"
          @click="toggle"
        >
          {{ value || number }}
        </BareButton>
      </template>
      <DropdownMenuItem
        v-for="(word, index) in words"
        :key="index"
        :class="placedElsewhere(word, index) ? 'line-through text-(--text-muted)' : ''"
        data-testid="fill-gap-word"
        @click="emit('choose', word)"
      >
        {{ word }}
      </DropdownMenuItem>
    </Popover>
    <span v-else class="inline-block w-36 align-middle">
      <TextInput
        :model-value="value"
        :disabled="disabled"
        class="py-0.5 text-sm"
        :placeholder="t('quiz.attempt.fillGapPlaceholder', { n: number })"
        data-testid="fill-gap-input"
        @update:model-value="typed => emit('choose', typed ?? '')"
      />
    </span>
    <IconButton
      v-if="value && !disabled"
      :icon="['fas', 'xmark']"
      :label="t('quiz.attempt.fillGapClear', { n: number })"
      class="text-xs text-(--text-muted)"
      data-testid="fill-gap-clear"
      @click="emit('choose', '')"
    />
  </span>
</template>
