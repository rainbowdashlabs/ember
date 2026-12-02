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

/** What whoever keeps an account's books does on it: book, move money to another account, and set the day its books start. A closed year takes none of it. */
defineProps<{
  editable: boolean
}>()

const emit = defineEmits<{
  book: []
  transfer: []
  opening: []
}>()

const {t} = useI18n()
</script>

<template>
  <ButtonRow>
    <PrimaryButton :icon="['fas', 'plus']" :disabled="!editable" data-testid="finance-booking-create" @click="emit('book')">
      {{ t('finance.bookings.create') }}
    </PrimaryButton>
    <SecondaryButton :icon="['fas', 'right-left']" :disabled="!editable" data-testid="finance-transfer-create" @click="emit('transfer')">
      {{ t('finance.bookings.transferCreate') }}
    </SecondaryButton>
    <SecondaryButton :icon="['fas', 'flag']" data-testid="finance-opening-open" @click="emit('opening')">
      {{ t('finance.opening.title') }}
    </SecondaryButton>
  </ButtonRow>
</template>
