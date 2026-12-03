/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import {StationPermission} from '@/api/generated/schema'
import TextInput from '@/components/input/text/TextInput.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {useSession} from '@/composables/useSession'

/**
 * Opens the entry page of a returned paper sheet from the code printed on it, for whoever may enter
 * and review answers. The QR code on the sheet leads to the same page.
 */
const {t} = useI18n()
const router = useRouter()
const {hasPermission} = useSession()
const id = useId()

const code = ref('')
const canReview = computed(() => hasPermission(StationPermission.TEST_REVIEW))
const typed = computed(() => code.value.trim().toUpperCase())

function open() {
  if (typed.value) router.push({name: 'quiz-paper-entry', params: {code: typed.value}})
}
</script>

<template>
  <form v-if="canReview" class="flex flex-col gap-2 sm:flex-row sm:items-end" data-testid="paper-code-entry" @submit.prevent="open">
    <div class="space-y-1 sm:w-64">
      <label :for="id" class="text-sm font-medium">{{ t('quiz.paperEntry.codeField') }}</label>
      <TextInput :id="id" v-model="code" :placeholder="t('quiz.paperEntry.codePlaceholder')" autocomplete="off"/>
    </div>
    <SecondaryButton type="submit" :icon="['fas', 'arrow-right']" :disabled="!typed">
      {{ t('quiz.paperEntry.openSheet') }}
    </SecondaryButton>
  </form>
</template>
