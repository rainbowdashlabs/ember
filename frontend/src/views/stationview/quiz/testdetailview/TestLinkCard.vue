/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {useRouter} from 'vue-router'
import {quiz} from '@/api'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * The link a test is taken by without a login, for the people running it: copied, opened as a page of its own with
 * a QR code large enough to scan from a projector, renewed or switched off. Renewing and switching off ask first, since the old
 * link then takes no new names; attempts already running go on either way.
 */
const props = defineProps<{
  testId: number
  /** Whether the test runs now; the link only opens it while it does. */
  open: boolean
  /** Whether the test is still running but its end has passed, when the link takes only make-up writers. */
  ended?: boolean
}>()

const {t} = useI18n()
const router = useRouter()

const url = ref<string | null>(null)
const asking = ref<'renew' | 'remove' | null>(null)
const copied = ref(false)

const {running: loading, failure: loadFailure, run: load} = useAsyncAction(async () => {
  url.value = (await quiz.getTestLink(props.testId)).url ?? null
})

const {running, failure, run: change} = useAsyncAction(async (kind: 'renew' | 'remove') => {
  if (kind === 'renew') {
    url.value = (await quiz.renewTestLink(props.testId)).url ?? null
  } else {
    await quiz.removeTestLink(props.testId)
    url.value = null
  }
  asking.value = null
})

function startRenew() {
  if (url.value) asking.value = 'renew'
  else change('renew')
}

async function copy() {
  if (!url.value) return
  try {
    await navigator.clipboard.writeText(url.value)
    copied.value = true
    setTimeout(() => (copied.value = false), 2000)
  } catch {
    copied.value = false
  }
}

onMounted(load)
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="test-link-card">
    <SubHeader>{{ t('quiz.testLink.title') }}</SubHeader>
    <FieldHint>{{ t('quiz.testLink.hint') }}</FieldHint>
    <Alert v-if="ended" variant="info" data-testid="test-link-make-up-only">{{ t('quiz.testLink.makeUpOnly') }}</Alert>
    <Alert v-else-if="!open" variant="info">{{ t('quiz.testLink.notOpen') }}</Alert>
    <FailureAlert :failure="loadFailure ?? failure"/>

    <template v-if="!loading && url">
      <div class="flex flex-col sm:flex-row gap-4 items-start">
        <div class="space-y-2 min-w-0 flex-1">
          <a :href="url" target="_blank" rel="noopener" class="break-all text-sm underline" data-testid="test-link-url">{{ url }}</a>
          <ButtonRow>
            <PrimaryButton :icon="['fas', 'qrcode']" data-testid="test-link-show"
                           @click="router.push({ name: 'quiz-test-link', params: { id: testId } })">
              {{ t('quiz.testLink.open') }}
            </PrimaryButton>
            <SecondaryButton :icon="['fas', copied ? 'check' : 'copy']" data-testid="test-link-copy" @click="copy">
              {{ copied ? t('quiz.testLink.copied') : t('quiz.testLink.copy') }}
            </SecondaryButton>
            <SecondaryButton :icon="['fas', 'rotate']" :disabled="running" data-testid="test-link-renew" @click="startRenew">
              {{ t('quiz.testLink.renew') }}
            </SecondaryButton>
            <ErrorButton :disabled="running" data-testid="test-link-remove" @click="asking = 'remove'">
              {{ t('quiz.testLink.remove') }}
            </ErrorButton>
          </ButtonRow>
        </div>
      </div>
      <Alert v-if="asking" variant="info" data-testid="test-link-confirm">
        <p>{{ asking === 'renew' ? t('quiz.testLink.renewConfirm') : t('quiz.testLink.removeConfirm') }}</p>
        <ButtonRow class="mt-2">
          <SecondaryButton @click="asking = null">{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton :disabled="running" data-testid="test-link-confirm-yes" @click="change(asking)">
            {{ t('common.confirm') }}
          </PrimaryButton>
        </ButtonRow>
      </Alert>
    </template>

    <PrimaryButton v-else-if="!loading" :icon="['fas', 'qrcode']" :disabled="running" data-testid="test-link-create" @click="startRenew">
      {{ t('quiz.testLink.create') }}
    </PrimaryButton>
  </NeutralContainer>
</template>
