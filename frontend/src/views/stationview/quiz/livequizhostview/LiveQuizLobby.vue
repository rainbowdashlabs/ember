/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import AuthImage from '@/components/display/AuthImage.vue'
import PageHeader from '@/components/typography/PageHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import { liveQuizQrUrl } from '@/api/liveQuiz'
import type { LiveQuizHostView, LiveQuizParticipant } from '@/api/generated/schema'

/**
 * The waiting room of a live quiz as the projector shows it: the address to type the code in and the code itself,
 * large enough to be read from the back of the room, the QR code beside them holding both, and the names of
 * everybody who joined.
 */
defineProps<{
  session: LiveQuizHostView
  participants: LiveQuizParticipant[]
}>()

const { t } = useI18n()
</script>

<template>
  <div class="flex flex-col gap-8" data-testid="live-lobby">
    <PageHeader>{{ session.title }}</PageHeader>
    <div class="flex flex-col lg:flex-row items-center gap-8">
      <AuthImage :src="liveQuizQrUrl(session.id)" :alt="t('quiz.live.host.qrAlt')"
                 class="w-64 h-64 sm:w-96 sm:h-96 bg-white rounded-lg p-2" data-testid="live-lobby-qr"/>
      <div class="flex flex-col gap-3 text-center lg:text-left">
        <MutedText size="base" class="text-xl">{{ t('quiz.live.host.joinAt') }}</MutedText>
        <span class="text-2xl sm:text-3xl font-medium break-all" data-testid="live-lobby-url">{{ session.joinAddress }}</span>
        <MutedText size="base" class="text-xl">{{ t('quiz.live.host.code') }}</MutedText>
        <span class="text-6xl sm:text-8xl font-bold tracking-widest text-primary" data-testid="live-lobby-code">{{ session.code }}</span>
      </div>
    </div>
    <div class="flex flex-col gap-3">
      <SubHeader>{{ t('quiz.live.host.joined', { count: participants.length }) }}</SubHeader>
      <MutedText v-if="participants.length === 0">{{ t('quiz.live.host.nobody') }}</MutedText>
      <ul class="flex flex-wrap gap-2" data-testid="live-lobby-names">
        <li v-for="participant in participants" :key="participant.memberId"
            class="px-4 py-2 rounded-full bg-primary/15 text-xl font-medium">{{ participant.name }}</li>
      </ul>
    </div>
  </div>
</template>
