/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import {formatIban} from '@/components/finance/iban'
import {showToast} from '@/util/toast'

/**
 * Where to pay by hand, for whoever transfers without scanning the payment code: the payee, the IBAN and the purpose,
 * each on a line of its own with a button that copies it. The IBAN is copied without spaces, the way banking forms
 * take it.
 */
const props = defineProps<{
  payee: string
  iban: string
  purpose: string
  /** Tells two such blocks on one page apart in their test ids. */
  testId?: string
}>()

const {t} = useI18n()

const lines = computed(() => [
  {key: 'payee', label: t('finance.transfer.payee'), shown: props.payee, copied: props.payee},
  {key: 'iban', label: t('finance.transfer.iban'), shown: formatIban(props.iban), copied: props.iban.replace(/\s+/g, '')},
  {key: 'purpose', label: t('finance.transfer.purpose'), shown: props.purpose, copied: props.purpose},
])

function copy(text: string) {
  void navigator.clipboard.writeText(text).then(() => showToast(t('finance.transfer.copied'), 'success'))
}
</script>

<template>
  <dl class="space-y-1 text-sm" :data-testid="testId">
    <div v-for="line in lines" :key="line.key" class="flex items-center gap-2">
      <dt class="w-32 shrink-0 text-(--text-muted)">{{ line.label }}</dt>
      <dd class="min-w-0 flex-1 break-words" :class="line.key === 'iban' ? 'font-mono' : ''">{{ line.shown }}</dd>
      <IconButton :icon="['fas', 'copy']" :label="t('finance.transfer.copy', {what: line.label})"
                  :data-testid="testId ? `${testId}-copy-${line.key}` : undefined" @click="copy(line.copied)"/>
    </div>
  </dl>
</template>
