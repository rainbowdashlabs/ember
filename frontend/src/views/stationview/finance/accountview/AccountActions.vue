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
 * What whoever keeps an account's books does on it: book, move money to another account, read a bank statement,
 * and set the day its books start. A closed year takes no booking or transfer, an archived account no statement.
 * Money moves only between accounts of one station, so an account a partner station shares offers no transfer.
 */
withDefaults(defineProps<{
  editable: boolean
  /** Whether the account is archived, which takes no bank statement. */
  archived?: boolean
  /** Whether money can be moved to another account from here; never on an account a partner station shares. */
  transfers?: boolean
  /** Whether the reader keeps the books of the whole account, who alone reads statements and sets the start of the books. */
  whole?: boolean
  /** Whether the whole account is shown rather than one fund of it, which alone sets the start of the books. */
  wholeShown?: boolean
}>(), {transfers: true, whole: true, wholeShown: true})

const emit = defineEmits<{
  book: []
  transfer: []
  statement: []
  opening: []
}>()

const {t} = useI18n()
</script>

<template>
  <ButtonRow>
    <PrimaryButton :icon="['fas', 'plus']" :disabled="!editable" data-testid="finance-booking-create" @click="emit('book')">
      {{ t('finance.bookings.create') }}
    </PrimaryButton>
    <SecondaryButton v-if="transfers" :icon="['fas', 'right-left']" :disabled="!editable" data-testid="finance-transfer-create" @click="emit('transfer')">
      {{ t('finance.bookings.transferCreate') }}
    </SecondaryButton>
    <SecondaryButton v-if="whole" :icon="['fas', 'file-import']" :disabled="archived" data-testid="finance-statement-open" @click="emit('statement')">
      {{ t('finance.statements.uploadTitle') }}
    </SecondaryButton>
    <SecondaryButton v-if="whole && wholeShown" :icon="['fas', 'flag']" data-testid="finance-opening-open" @click="emit('opening')">
      {{ t('finance.opening.title') }}
    </SecondaryButton>
  </ButtonRow>
</template>
