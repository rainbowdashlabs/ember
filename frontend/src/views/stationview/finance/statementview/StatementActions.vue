/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'

/**
 * What a statement offers as a whole: going back to the account, and while it is under review confirming the lines
 * whose choice is complete and throwing the statement away while none of its lines is confirmed.
 */
defineProps<{
  accountId: number
  /** Where the statement's account is. */
  accountHref: string
  /** How many lines are ready to be confirmed. */
  count: number
  running: boolean
  discardable: boolean
  /** Whether every line is confirmed, which leaves nothing to confirm or throw away. */
  done?: boolean
}>()

const emit = defineEmits<{
  confirm: []
  discard: []
}>()

const {t} = useI18n()
</script>

<template>
  <ButtonRow>
    <PrimaryButton v-if="!done" :icon="['fas', 'check']" :disabled="running || count === 0" data-testid="finance-statement-confirm" @click="emit('confirm')">
      {{ t('finance.statements.confirm', {count}) }}
    </PrimaryButton>
    <SecondaryButton :icon="['fas', 'building-columns']" :to="accountHref" data-testid="finance-statement-to-account">
      {{ t('finance.statements.toAccount') }}
    </SecondaryButton>
    <SecondaryButton v-if="discardable && !done" :icon="['fas', 'trash']" data-testid="finance-statement-discard" @click="emit('discard')">
      {{ t('finance.statements.discard') }}
    </SecondaryButton>
  </ButtonRow>
</template>
