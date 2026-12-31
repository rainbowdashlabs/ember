/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {ProfileField} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import {moveInColumn} from './columnNavigation'
import ProfileValueInput from './ProfileValueInput.vue'

/**
 * One answer of one member in the edit mode of the list: its box, whether it changed and why it was turned away. The
 * box keeps a distance from the edges when it is scrolled to, where the page's header and the bar of the mode are.
 */
const value = defineModel<string>({required: true})

const props = defineProps<{
  field: ProfileField
  /** Whose answer it is, which together with the field names the box for a screen reader. */
  memberName: string
  changed: boolean
  problem?: string
}>()

const {t} = useI18n()

const cell = ref<HTMLElement | null>(null)

function onKey(event: KeyboardEvent) {
  if (cell.value) moveInColumn(event, cell.value)
}

const mark = computed(() => {
  if (props.problem) return 'ring-2 ring-error'
  return props.changed ? 'ring-2 ring-primary' : ''
})
</script>

<template>
  <div ref="cell" class="min-w-36 [&_input]:scroll-mb-48 [&_input]:scroll-mt-24 [&_select]:scroll-mb-48 [&_select]:scroll-mt-24" data-testid="value-cell" :data-changed="changed" :data-value-column="field.id" data-typed-entry @click.stop>
    <div :class="mark" class="rounded-lg">
      <ProfileValueInput
          v-model="value"
          :aria-label="t('membersList.edit.cell', {field: field.name, member: memberName})"
          :field="field"
          @keydown="onKey"
      />
    </div>
    <MutedText v-if="problem" class="text-error" data-testid="value-problem" size="xs" tag="p">{{ problem }}</MutedText>
  </div>
</template>
