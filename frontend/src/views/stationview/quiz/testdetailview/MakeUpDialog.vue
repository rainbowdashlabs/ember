/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import MutedText from '@/components/typography/MutedText.vue'
import EmptyHint from '@/components/typography/EmptyHint.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import DateTimeInput from '@/components/input/datetime/DateTimeInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import {quiz} from '@/api'
import type {MakeUpCandidate, MakeUpResult} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'
import {formatDateTime, instantToLocalInput, localInputToInstant} from '@/util/format'
import {latestGrant} from './makeUp'

/**
 * Lets everybody who could have written the test and has not in as make-up writers, until a closing time or, ticked
 * so, for as long as the test is not closed. Run again with a later time, it moves the end of their grants. Each
 * member shows the grant they hold already, and the earliest closing time that shortens none of them is offered as
 * the lower bound.
 */
const props = defineProps<{
  testId: number
  /** Whether the practical part can be waived for all of them: the test has one and the reader manages tests. */
  offersWithoutPractical: boolean
}>()

const show = defineModel<boolean>({required: true})

const {t} = useI18n()

const candidates = ref<MakeUpCandidate[]>([])
const loading = ref(false)
const saving = ref(false)
const failure = ref<Failure | null>(null)
const closesAt = ref('')
const withoutEnd = ref(false)
const withoutPractical = ref(false)
const result = ref<MakeUpResult | null>(null)

const latest = computed(() => latestGrant(candidates.value))
/** The latest grant's closing time where it lies ahead, the earliest a new one may be. */
const ahead = computed(() => {
  const at = latest.value.closesAt
  return at && Date.parse(at) > Date.now() ? at : null
})
const minimum = computed(() => instantToLocalInput(ahead.value ?? new Date().toISOString()))
const ready = computed(() => candidates.value.length > 0 && (withoutEnd.value || !!localInputToInstant(closesAt.value)))

async function loadCandidates() {
  candidates.value = await quiz.listMakeUpCandidates(props.testId)
  if (latest.value.openEnded) withoutEnd.value = true
}

watch(show, async open => {
  if (!open) return
  result.value = null
  failure.value = null
  loading.value = true
  try {
    await loadCandidates()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    loading.value = false
  }
}, {immediate: true})

function grantOf(candidate: MakeUpCandidate): string {
  if (!candidate.granted) return t('quiz.makeUp.notGranted')
  return candidate.closesAt ? t('quiz.makeUp.grantedUntil', {date: formatDateTime(candidate.closesAt)}) : t('quiz.makeUp.grantedOpen')
}

async function admit() {
  saving.value = true
  failure.value = null
  result.value = null
  try {
    const closing = withoutEnd.value ? null : localInputToInstant(closesAt.value)
    result.value = await quiz.admitMakeUp(props.testId, closing, props.offersWithoutPractical && withoutPractical.value)
    await loadCandidates()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Modal v-model="show" size="lg">
    <div class="space-y-4" data-testid="make-up-dialog">
      <SubHeader>{{ t('quiz.makeUp.title') }}</SubHeader>
      <FieldHint>{{ t('quiz.makeUp.hint') }}</FieldHint>
      <Spinner v-if="loading" />
      <EmptyHint v-else-if="candidates.length === 0" data-testid="make-up-none">{{ t('quiz.makeUp.none') }}</EmptyHint>
      <ul v-else class="max-h-64 divide-y divide-(--border) overflow-y-auto">
        <li v-for="candidate in candidates" :key="candidate.memberId" class="flex flex-wrap items-center justify-between gap-2 py-1.5" data-testid="make-up-candidate">
          <span>{{ candidate.name || t('quiz.makeUp.unnamed') }}</span>
          <InfoBadge v-if="candidate.granted">{{ grantOf(candidate) }}</InfoBadge>
          <SecondaryBadge v-else>{{ grantOf(candidate) }}</SecondaryBadge>
        </li>
      </ul>
      <label class="flex items-center gap-2 text-sm" data-testid="make-up-without-end">
        <CheckboxInput v-model="withoutEnd" :disabled="latest.openEnded" />
        <span>{{ t('quiz.makeUp.withoutEnd') }}</span>
      </label>
      <div v-if="!withoutEnd">
        <FieldLabel hint class="mb-1">{{ t('quiz.makeUp.closesAt') }}</FieldLabel>
        <DateTimeInput v-model="closesAt" :min="minimum" />
        <MutedText v-if="ahead" tag="p" size="sm" data-testid="make-up-at-least">
          {{ t('quiz.makeUp.atLeast', {date: formatDateTime(ahead)}) }}
        </MutedText>
      </div>
      <MutedText v-if="latest.openEnded" tag="p" size="sm" data-testid="make-up-open-ended">{{ t('quiz.makeUp.openEndedHeld') }}</MutedText>
      <label v-if="offersWithoutPractical" class="flex items-center gap-2 text-sm" data-testid="make-up-without-practical">
        <CheckboxInput v-model="withoutPractical" />
        <span>{{ t('quiz.practical.withoutPractical') }}</span>
      </label>
      <Alert v-if="result" variant="success" data-testid="make-up-result">
        {{ t('quiz.makeUp.result', {added: result.added, moved: result.moved}) }}
      </Alert>
      <FailureAlert :failure="failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.close') }}</SecondaryButton>
        <PrimaryButton :disabled="loading || saving || !ready" data-testid="make-up-confirm" @click="admit">
          {{ t('quiz.makeUp.confirm', {count: candidates.length}) }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
