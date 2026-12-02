/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import {formatIban} from './accounts'
import {compactIban, ibanChecksumFits} from './iban'

/**
 * An IBAN field. It takes the IBAN with spaces or without and groups it in blocks of four once the
 * field is left. While the check digits do not fit, a hint shows under it; it does not keep the IBAN
 * from being saved, since the server decides.
 */
const iban = defineModel<string>({required: true})

defineProps<{
  /** What the field answers to in a test. */
  testId?: string
}>()

const {t} = useI18n()
const doubtful = computed(() => compactIban(iban.value).length >= 15 && !ibanChecksumFits(iban.value))

function group() {
  if (iban.value.trim() !== '') iban.value = formatIban(iban.value)
}
</script>

<template>
  <div class="space-y-1">
    <TextInput v-model="iban" class="font-mono" autocomplete="off" :data-testid="testId" @blur="group"/>
    <p v-if="doubtful" class="text-sm text-error" :data-testid="testId ? `${testId}-doubt` : undefined">{{ t('finance.iban.doubtful') }}</p>
  </div>
</template>
