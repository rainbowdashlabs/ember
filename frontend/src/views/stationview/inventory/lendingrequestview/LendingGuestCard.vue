/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {GuestDetail} from '@/api/generated/schema'
import {formatDateTime} from '@/util/format'

/**
 * Who a guest is that the station lends to: how to reach them, what they answered to the station's questions, as the
 * questions were worded when they answered, and when they agreed to the rental terms.
 */
const props = defineProps<{
  guest: GuestDetail
}>()

const {t} = useI18n()

/** The mail as a link that writes to it and to nothing more, whatever the guest typed. */
const mailHref = computed(() => `mailto:${encodeURIComponent(props.guest.mail)}`)

/** The phone as a link to dial, kept to digits and plus; the number is shown as the guest typed it. */
const phoneHref = computed(() => `tel:${(props.guest.phone ?? '').replace(/[^0-9+]/g, '')}`)
</script>

<template>
  <NeutralContainer class="mb-4 space-y-3" data-testid="lending-guest-card">
    <SubHeader>{{ t('lendingGuest.title') }}</SubHeader>
    <div class="grid grid-cols-1 gap-2 text-sm sm:grid-cols-2">
      <div><span class="font-medium">{{ t('lendingGuest.name') }}:</span> {{ guest.name }}</div>
      <div>
        <span class="font-medium">{{ t('lendingGuest.mail') }}:</span>
        <a :href="mailHref" class="underline" data-testid="lending-guest-mail">{{ guest.mail }}</a>
      </div>
      <div v-if="guest.phone">
        <span class="font-medium">{{ t('lendingGuest.phone') }}:</span>
        <a :href="phoneHref" class="underline" data-testid="lending-guest-phone">{{ guest.phone }}</a>
      </div>
    </div>
    <dl v-if="guest.answers.length > 0" class="space-y-2 text-sm" data-testid="lending-guest-answers">
      <div v-for="answer in guest.answers" :key="answer.fieldId">
        <dt class="font-medium">{{ answer.question }}</dt>
        <dd class="whitespace-pre-line">{{ answer.answer }}</dd>
      </div>
    </dl>
    <MutedText v-if="guest.consentAt" tag="p" data-testid="lending-guest-consent">
      {{ t('lendingGuest.consentAt', {time: formatDateTime(guest.consentAt)}) }}
    </MutedText>
  </NeutralContainer>
</template>
