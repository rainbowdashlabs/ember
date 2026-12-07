/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Alert from '@/components/feedback/Alert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import AuthImage from '@/components/display/AuthImage.vue'
import {quiz} from '@/api'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * The link of a test and its QR code on a page of their own, large enough to show on a projector while the test
 * runs. It shows nothing else of the test, so it can stay open in front of the group. Without a link one can be
 * created here; renewing and switching it off stay on the test's page.
 */
const {t} = useI18n()
const route = useRoute()

const testId = computed(() => Number(route.params.id))
const title = ref('')
const url = ref<string | null>(null)
const version = ref(0)

const {loading, failure} = useAsyncLoader(async () => {
  const [link, detail] = await Promise.all([quiz.getTestLink(testId.value), quiz.getTest(testId.value)])
  url.value = link.url ?? null
  title.value = detail.test.title
})

const {running, failure: createFailure, run: create} = useAsyncAction(async () => {
  url.value = (await quiz.renewTestLink(testId.value)).url ?? null
  version.value++
})
</script>

<template>
  <ViewContent :title="title || t('pages.quiz-test-link.title')" :subtitle="t('pages.quiz-test-link.subtitle')">
    <Spinner v-if="loading" size="lg"/>
    <FailureAlert :failure="failure ?? createFailure"/>
    <div v-if="!loading && url" class="flex flex-col items-center gap-6 py-4" data-testid="test-link-page">
      <AuthImage :src="quiz.testLinkQrUrl(testId, version)" :alt="t('quiz.testLink.qrAlt')"
                 class="w-72 h-72 sm:w-[28rem] sm:h-[28rem] bg-white rounded-lg p-2" data-testid="test-link-page-qr"/>
      <p class="text-lg text-center">{{ t('quiz.testLink.scanHint') }}</p>
      <p class="font-mono text-base sm:text-xl break-all text-center" data-testid="test-link-page-url">{{ url }}</p>
    </div>
    <div v-else-if="!loading && !failure" class="space-y-3">
      <Alert variant="info">{{ t('quiz.testLink.noLink') }}</Alert>
      <PrimaryButton :icon="['fas', 'qrcode']" :disabled="running" data-testid="test-link-page-create" @click="create">
        {{ t('quiz.testLink.create') }}
      </PrimaryButton>
    </div>
  </ViewContent>
</template>
