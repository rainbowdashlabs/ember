/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import {StationPermission, type PracticalRequest, type PracticalSettings, type PracticalTemplate} from '@/api/generated/schema'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useSession} from '@/composables/useSession'
import {describeFailure} from '@/util/failure'
import PracticalCurrentRun from './practicalsettings/PracticalCurrentRun.vue'
import PracticalSettingsForm from './practicalsettings/PracticalSettingsForm.vue'
import {releasesAttempts} from './practicalsettings/practicalSettings'

/**
 * The practical part of a test, for whoever configures it: the protocol whose run the test starts for itself, which
 * the person is put on when they hand in, and a pass threshold over both parts. Choosing another protocol lets the
 * attempts go of the run entries they counted, so that is asked about first whenever there are any. The settings are
 * handed up each time they are read, so the page knows whether the test has a practical part.
 */
const props = defineProps<{
  testId: number
}>()

const emit = defineEmits<{
  loaded: [settings: PracticalSettings]
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const canConfigure = computed(() => hasPermission(StationPermission.TEST_CONFIGURE))
const settings = ref<PracticalSettings | null>(null)
const templates = ref<PracticalTemplate[]>([])
const saving = ref(false)

const {loading, failure, reload} = useAsyncLoader(async isCurrent => {
  const [loaded, offered] = await Promise.all([quiz.getPractical(props.testId), quiz.listPracticalTemplates()])
  if (!isCurrent()) return
  settings.value = loaded
  templates.value = offered
  emit('loaded', loaded)
}, {autoLoad: canConfigure.value})

async function write(request: PracticalRequest) {
  saving.value = true
  failure.value = null
  try {
    await quiz.setPractical(props.testId, request)
    await reload()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}

const releasing = useConfirmAction<PracticalRequest>({
  onConfirm: write,
  failure,
})

function save(request: PracticalRequest) {
  if (settings.value && releasesAttempts(settings.value, request.protocolId ?? null)) releasing.request(request)
  else void write(request)
}
</script>

<template>
  <NeutralContainer v-if="canConfigure" class="space-y-3" data-testid="practical-settings">
    <SubHeader>{{ t('quiz.practical.title') }}</SubHeader>
    <MutedText tag="p" size="sm">{{ t('quiz.practical.hint') }}</MutedText>
    <FailureAlert :failure="failure"/>
    <Spinner v-if="loading"/>
    <template v-else-if="settings">
      <PracticalCurrentRun :run="settings.run"/>
      <PracticalSettingsForm :settings="settings" :templates="templates" :busy="saving" @save="save"/>
    </template>
    <ConfirmDeleteModal
        v-model="releasing.show.value"
        :title="t('quiz.practical.releaseTitle')"
        :message="t('quiz.practical.releaseMessage', {count: settings?.linkedAttempts ?? 0})"
        :confirm-label="t('quiz.practical.releaseConfirm')"
        @confirm="releasing.confirm"
    />
  </NeutralContainer>
</template>
