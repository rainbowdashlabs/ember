/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Alert from '@/components/feedback/Alert.vue'
import {auth} from '@/api'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Asks for a new confirmation mail after a sign-in was refused for an address nobody has confirmed.
 * Without it the person is stuck: the link they once had may have ended with a password set for them,
 * and the sign-in itself never sends another.
 */
const props = defineProps<{
  /** What was typed to sign in: the address or the sign-in name. */
  identifier: string
}>()

const {t} = useI18n()
const sent = ref(false)

const {running, error, run: resend} = useAsyncAction(async () => {
  await auth.resendVerification({email: props.identifier})
  sent.value = true
})
</script>

<template>
  <div class="space-y-2" data-testid="resend-confirmation">
    <Alert v-if="sent" variant="success">{{ t('login.confirmationSent') }}</Alert>
    <Alert v-else-if="error" variant="error">{{ error }}</Alert>
    <SecondaryButton v-if="!sent" type="button" class="w-full" :icon="['fas', 'envelope']" :disabled="running"
                     @click="resend()">
      {{ t('login.resendConfirmation') }}
    </SecondaryButton>
  </div>
</template>
