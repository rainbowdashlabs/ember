/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {LendingRequest} from '@/api/generated/schema'
import {useLendsDirectly} from '../lendtomember/useLendsDirectly'
import LendToGuestDialog from './LendToGuestDialog.vue'

/** Opens the dialog that lends the station's gear to a guest, for a lending manager of a station that lends. */
const emit = defineEmits<{
  lent: [loan: LendingRequest]
}>()

const {t} = useI18n()
const shown = useLendsDirectly()
const open = ref(false)
</script>

<template>
  <template v-if="shown">
    <SecondaryButton :icon="['fas', 'user-plus']" data-testid="lend-to-guest-open" @click="open = true">
      {{ t('lendToGuest.open') }}
    </SecondaryButton>
    <LendToGuestDialog v-if="open" v-model="open" @lent="emit('lent', $event)"/>
  </template>
</template>
