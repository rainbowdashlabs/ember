/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import SharedLinkShell from './SharedLinkShell.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'

/**
 * Where a live quiz is joined by typing the code the projector shows, for whoever does not scan its QR code. The
 * code is read in any case and with spaces around it; the names to pick from follow on the quiz's own page.
 */
const { t } = useI18n()
const router = useRouter()

const code = ref('')
const typed = computed(() => code.value.replace(/\s/g, '').toUpperCase())

async function open() {
  if (!typed.value) return
  await router.push({ name: 'shared-live-quiz', params: { code: typed.value } })
}
</script>

<template>
  <SharedLinkShell :brand="null">
    <form class="space-y-4 max-w-md mx-auto" data-testid="live-code-page" @submit.prevent="open">
      <SectionHeader>{{ t('quiz.live.code.title') }}</SectionHeader>
      <FieldHint>{{ t('quiz.live.code.hint') }}</FieldHint>
      <TextInput v-model="code" :placeholder="t('quiz.live.code.placeholder')" autocomplete="off"
                 class="text-3xl tracking-widest uppercase text-center" data-testid="live-code-input"/>
      <PrimaryButton type="submit" :disabled="!typed" class="w-full" data-testid="live-code-go">{{ t('quiz.live.code.go') }}</PrimaryButton>
    </form>
  </SharedLinkShell>
</template>
