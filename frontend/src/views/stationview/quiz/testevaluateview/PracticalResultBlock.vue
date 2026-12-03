/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import {StationPermission, type CombinedResult} from '@/api/generated/schema'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PassedBadge from '@/components/quiz/practicalresult/PassedBadge.vue'
import {hasPractical} from '@/components/quiz/practicalresult/practicalResult'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import PracticalResultRows from './PracticalResultRows.vue'
import PracticalTakeOver from './PracticalTakeOver.vue'

/**
 * The result of an attempt over theory and practice, for a test with a practical part: both parts,
 * the total and whether it was passed once that is decided. A test without one shows only whether
 * the theory passed its threshold, where it has one. Where the person already has a result in the
 * run that this attempt does not count yet, a reviewer can count it in. The result is read again
 * whenever `refreshKey` changes, which grading the attempt on the page does.
 */
const props = defineProps<{
  attemptId: number
  refreshKey?: string | number | boolean
}>()

const {t} = useI18n()
const {hasPermission} = useSession()
const result = ref<CombinedResult | null>(null)

const canReview = computed(() => hasPermission(StationPermission.TEST_REVIEW))
const practical = computed(() => result.value !== null && hasPractical(result.value))
const offered = computed(() => canReview.value ? result.value?.offeredEntry ?? null : null)

const {failure, reload} = useAsyncLoader(async isCurrent => {
  const loaded = await quiz.getAttemptPractical(props.attemptId)
  if (isCurrent()) result.value = loaded
})

watch(() => [props.attemptId, props.refreshKey], () => { void reload() })
</script>

<template>
  <div v-if="failure || practical || (result?.theoryGraded && result.passed !== null)" class="space-y-3" data-testid="practical-result">
    <FailureAlert :failure="failure"/>
    <NeutralContainer v-if="result && practical" class="space-y-2">
      <PracticalResultRows :result="result"/>
    </NeutralContainer>
    <div v-else-if="result && result.theoryGraded && result.passed !== null" class="flex items-center gap-2 text-sm">
      <span>{{ t('quiz.practical.theoryThreshold') }}</span>
      <PassedBadge :passed="result.passed"/>
    </div>
    <PracticalTakeOver v-if="offered !== null" :attempt-id="attemptId" :run-member-id="offered" @taken="reload"/>
  </div>
</template>
