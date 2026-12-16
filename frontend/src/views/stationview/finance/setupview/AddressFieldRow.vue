/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'

/**
 * One profile field of the address, with the line it fills on a receipt and the button that takes it out again. A
 * field that is no longer offered carries a red badge, so it is taken out.
 */
defineProps<{
  name: string
  /** Where the field stands in the address, counted from zero. */
  index: number
  /** Set where the field is no longer one the address can be read from. */
  gone?: boolean
}>()

const emit = defineEmits<{
  remove: []
}>()

const {t} = useI18n()
</script>

<template>
  <div class="flex items-center gap-2 rounded-theme border border-(--border) px-3 py-1.5">
    <span class="w-5 text-center text-xs text-(--text-muted) tabular-nums">{{ index + 1 }}</span>
    <span class="min-w-0 flex-1 truncate text-sm font-medium">{{ name }}</span>
    <ErrorBadge v-if="gone" data-testid="finance-address-field-gone">{{ t('finance.settings.addressFieldGone') }}</ErrorBadge>
    <IconButton :icon="['fas', 'xmark']" :label="t('finance.settings.addressFieldRemove', {name})" data-testid="finance-address-field-remove" @click="emit('remove')"/>
  </div>
</template>
