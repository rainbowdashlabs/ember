/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import type {FinanceChange} from '@/api/generated/schema'
import {useChangeText} from '@/components/finance/changes'

/**
 * The fields of one change: each changed field with its old value struck through and its new one beside it, or the
 * values of a removed thing as they were.
 */
const props = defineProps<{
  entry: FinanceChange
}>()

const {fields} = useChangeText()
const shown = computed(() => fields(props.entry))
</script>

<template>
  <dl v-if="shown.length > 0" class="grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5 text-sm" :data-testid="`finance-change-fields-${entry.subject}-${entry.action}-${entry.id}`">
    <template v-for="field in shown" :key="field.key">
      <dt class="text-muted">{{ field.name }}</dt>
      <dd class="min-w-0 break-words">
        <span v-if="field.before && field.after" class="text-error line-through">{{ field.before }}</span>
        <span v-if="field.before && field.after" aria-hidden="true"> → </span>
        <span :class="field.after ? 'text-success' : ''">{{ field.after || field.before }}</span>
      </dd>
    </template>
  </dl>
</template>
