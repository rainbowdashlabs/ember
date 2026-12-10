/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'

/**
 * Opens or closes the public rental. A station that cannot send mail cannot open it, because guests confirm and
 * follow their requests by mail; the reason shows beside the switch, which still closes a rental that is open.
 */
defineProps<{
  canOpen: boolean
}>()

const enabled = defineModel<boolean>({required: true})

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="space-y-3">
    <ToggleSetting v-model="enabled" :label="t('lendingRental.enabled')" :hint="t('lendingRental.enabledHint')"
                   :disabled="!canOpen && !enabled" data-testid="rental-enabled"/>
    <Alert v-if="!canOpen" variant="info" data-testid="rental-cannot-open">{{ t('lendingRental.cannotOpen') }}</Alert>
  </NeutralContainer>
</template>
