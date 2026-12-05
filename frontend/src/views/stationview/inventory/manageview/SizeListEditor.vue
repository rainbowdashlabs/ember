/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onClickOutside, onKeyStroke} from '@vueuse/core'
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import SizeQuickPick from './SizeQuickPick.vue'

/**
 * The sizes of a new inventory, written one by one or picked as a run from the quick pick.
 *
 * <p>Creating an inventory and the creation wizard both mount this list, so typing, picking and
 * removing a size work the same in both.
 */
const sizes = defineModel<string[]>({required: true})

const {t} = useI18n()

const newSizeLabel = ref('')
const showQuickPick = ref(false)
const quickPickRef = ref<HTMLElement | null>(null)

/**
 * Closes the size list when the pointer lands somewhere else.
 *
 * <p>It used to close as soon as the pointer left the row it hangs under, and the few pixels between
 * the button and the list are outside that row, so reaching the list at all meant chasing it. It
 * stays open now until it is used, cancelled, or left alone.
 */
onClickOutside(quickPickRef, () => {
  showQuickPick.value = false
})

onKeyStroke('Escape', () => {
  showQuickPick.value = false
})

/**
 * Adds a run of sizes at once, keeping the order the field showed them in and skipping any the
 * inventory already has.
 */
function addMany(labels: string[]) {
  const known = new Set(sizes.value)
  sizes.value = [...sizes.value, ...labels.filter(label => !known.has(label))]
  showQuickPick.value = false
}

function addSize() {
  if (!newSizeLabel.value.trim()) return
  sizes.value = [...sizes.value, newSizeLabel.value.trim()]
  newSizeLabel.value = ''
}

function removeSize(index: number) {
  sizes.value = sizes.value.filter((_, i) => i !== index)
}
</script>

<template>
  <div ref="quickPickRef" class="relative flex items-center gap-2">
    <TextInput v-model="newSizeLabel" :placeholder="t('inventory.manage.sizeLabel')" class="flex-1" data-testid="size-label" @keyup.enter="addSize" />
    <SecondaryButton :disabled="!newSizeLabel.trim()" data-testid="size-add" @click="addSize">
      <font-awesome-icon :icon="['fas', 'plus']" />
    </SecondaryButton>
    <SecondaryButton data-testid="size-quick-open" @click="showQuickPick = !showQuickPick">
      {{ t('inventory.manage.quickSizes') }}
    </SecondaryButton>

    <div v-if="showQuickPick" class="absolute top-full right-0 z-20 mt-1 w-max max-w-full">
      <SizeQuickPick @add="addMany" @close="showQuickPick = false"/>
    </div>
  </div>

  <div v-if="sizes.length > 0" class="space-y-1" data-testid="size-list">
    <div v-for="(size, idx) in sizes" :key="idx" class="flex items-center justify-between rounded-lg px-3 py-2 border border-bg-light-accent dark:border-bg-dark-accent">
      <span class="text-sm">{{ size }}</span>
      <MutedIconButton :icon="['fas', 'xmark']" :label="t('common.delete')" hover="error" class="text-sm" @click="removeSize(idx)"/>
    </div>
  </div>
</template>
