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
 * What the review of a statement offers as a whole: confirming the lines whose choice is complete, going back to
 * the account, and throwing the statement away while none of its lines is confirmed.
 */
defineProps<{
  accountId: number
  /** Where the statement's account is. */
  accountHref: string
  /** How many lines are ready to be confirmed. */
  count: number
  running: boolean
  discardable: boolean
}>()

const emit = defineEmits<{
  confirm: []
  discard: []
}>()

const {t} = useI18n()
</script>

<template>
  <ButtonRow>
    <PrimaryButton :icon="['fas', 'check']" :disabled="running || count === 0" data-testid="finance-statement-confirm" @click="emit('confirm')">
      {{ t('finance.statements.confirm', {count}) }}
    </PrimaryButton>
    <SecondaryButton :icon="['fas', 'building-columns']" :to="accountHref" data-testid="finance-statement-to-account">
      {{ t('finance.statements.toAccount') }}
    </SecondaryButton>
    <SecondaryButton v-if="discardable" :icon="['fas', 'trash']" data-testid="finance-statement-discard" @click="emit('discard')">
      {{ t('finance.statements.discard') }}
    </SecondaryButton>
  </ButtonRow>
</template>
