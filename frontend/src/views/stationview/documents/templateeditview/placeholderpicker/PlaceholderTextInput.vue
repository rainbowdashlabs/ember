/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {defineAsyncComponent, ref, useTemplateRef} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Placeholder} from '@/api/generated/schema'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import PlaceholderPopover from './PlaceholderPopover.vue'
import {ifSourceOf} from './useIfDialog'

/**
 * The dialog of a text picked by a condition. It holds texts of this kind itself, so it is loaded when it is
 * first needed, which keeps the two from importing each other.
 */
const IfDialog = defineAsyncComponent(() => import('./IfDialog.vue'))

/**
 * A one line text that takes placeholders, such as the title of a template, its placeholders shown as chips
 * ({@link PlaceholderChipInput}), with the picker beside it putting a placeholder where the cursor was. Where
 * the room is narrow, such as the settings of a field beside the page, the picker sits under the text so the
 * text keeps the whole width.
 *
 * <p>Beside the picker, "Wenn …" puts in a text a condition picks ({@code {{if(...)}}}), and a click on such a
 * chip opens it again in the same dialog.
 */
const text = defineModel<string>({required: true})

withDefaults(defineProps<{
  placeholders: Placeholder[]
  legal: boolean
  /** What the empty field shows. */
  prompt?: string
  /** What the field is called, for a screen reader. */
  ariaLabel?: string
  /** The test id of the editable text. */
  testId?: string
  /** Whether a text picked by a condition can be put in; the texts within that dialog take none. */
  conditional?: boolean
}>(), {prompt: undefined, ariaLabel: undefined, testId: undefined, conditional: true})

const {t} = useI18n()
const input = useTemplateRef<InstanceType<typeof PlaceholderChipInput>>('input')

const ifOpen = ref(false)
const ifSource = ref<string | null>(null)
const ifPosition = ref<number | null>(null)

function newIf() {
  ifSource.value = null
  ifPosition.value = null
  ifOpen.value = true
}

function openChip(token: string, position: number) {
  const source = ifSourceOf(token)
  if (source === null) return
  ifSource.value = source
  ifPosition.value = position
  ifOpen.value = true
}

function saveIf(token: string) {
  if (ifPosition.value === null) input.value?.insert(token)
  else input.value?.replaceChip(ifPosition.value, token)
}
</script>

<template>
  <div class="@container">
    <div class="flex flex-col items-end gap-1 @md:flex-row @md:items-center @md:gap-2">
      <PlaceholderChipInput ref="input" v-model="text" class="w-full @md:flex-1" :prompt="prompt" :aria-label="ariaLabel"
                            :test-id="testId" @chip="openChip"/>
      <div class="flex shrink-0 items-center gap-1">
        <SecondaryButton v-if="conditional" :icon="['fas', 'code-branch']" data-testid="if-insert" @click="newIf">
          {{ t('documentTemplates.ifInsert') }}
        </SecondaryButton>
        <PlaceholderPopover :placeholders="placeholders" :legal="legal" @pick="choice => input?.insert(choice.key)"/>
      </div>
    </div>
    <IfDialog v-if="conditional && ifOpen" v-model="ifOpen" :placeholders="placeholders" :legal="legal" :source="ifSource"
              @save="saveIf"/>
  </div>
</template>
