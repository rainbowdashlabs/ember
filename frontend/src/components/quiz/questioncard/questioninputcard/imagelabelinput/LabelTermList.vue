/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import BaseButton from '@/components/button/BaseButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {LabelTerm} from './imageLabel'

/**
 * The terms not yet on the picture, as chips. Clicking one picks it (and clicking it again lets it go);
 * with a mouse it can also be carried onto the picture straight away. Escape on a term lets go of the pick.
 */
defineProps<{
  terms: LabelTerm[]
  pickedTermId: string | null
  disabled: boolean
}>()

const emit = defineEmits<{
  pick: [termId: string, byKeyboard: boolean]
  dragStart: [event: PointerEvent, termId: string]
  cancel: []
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-2">
    <MutedText tag="p">{{ t('quiz.labelInput.terms') }}</MutedText>
    <ul v-if="terms.length > 0" class="flex flex-wrap gap-2">
      <li v-for="term in terms" :key="term.id">
        <BaseButton
          :disabled="disabled"
          :aria-pressed="pickedTermId === term.id"
          class="border select-none cursor-grab"
          :class="pickedTermId === term.id
            ? 'border-primary bg-primary/10 text-primary ring-1 ring-primary/30'
            : 'border-bg-light-accent dark:border-bg-dark-accent hover:border-primary'"
          @click="(event: MouseEvent) => emit('pick', term.id, event.detail === 0)"
          @pointerdown="emit('dragStart', $event, term.id)"
          @keydown.esc="emit('cancel')"
        >
          {{ term.text }}
        </BaseButton>
      </li>
    </ul>
    <MutedText v-else tag="p">{{ t('quiz.labelInput.allPlaced') }}</MutedText>
  </div>
</template>
