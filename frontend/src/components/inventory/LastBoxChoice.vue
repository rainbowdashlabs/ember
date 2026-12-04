/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'

/**
 * The choice a take-back offers where the piece remembers the box it lay in before it was handed out:
 * ticked, it goes back into that box; unticked, it is left without a place and the box is forgotten. Shows nothing while no box
 * is known.
 */
defineProps<{
  /** The path of the remembered box, or `null` where there is none to offer. */
  path: string | null
}>()

const model = defineModel<boolean>({required: true})

const {t} = useI18n()
</script>

<template>
  <label v-if="path" class="flex items-center gap-2 text-sm" data-testid="last-box-choice">
    <CheckboxInput v-model="model"/>
    <span>{{ t('inventory.lastBox.backInto', {path}) }}</span>
  </label>
</template>
