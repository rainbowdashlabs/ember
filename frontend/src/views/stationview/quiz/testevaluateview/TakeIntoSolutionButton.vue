/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import {quiz} from '@/api'
import {StationPermission} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * A plus beside a part of an answer that counts as right but is not in the question's solution yet: it takes the
 * part into the accepted answers of an enumeration, or as a further variant into its gap. Shown only to those who
 * may edit catalogs; once taken, a check stands in its place.
 */
const props = defineProps<{
  questionId: number
  answer: string
  /** The gap the answer belongs to, for a gap text only. */
  gapIndex?: number | null
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const taken = ref(false)

const {running, run} = useAsyncAction(async () => {
  await quiz.addSampleAnswer(props.questionId, props.answer, props.gapIndex ?? null)
  taken.value = true
  return true
})
</script>

<template>
  <template v-if="hasPermission(StationPermission.TEST_CATALOG_EDIT)">
    <font-awesome-icon v-if="taken" :icon="['fas', 'check']" class="text-success text-xs" :title="t('quiz.evaluate.takenIntoSolution')" data-testid="taken-into-solution" />
    <IconButton v-else :icon="['fas', 'plus']" :label="t('quiz.evaluate.takeIntoSolution', {answer})" :disabled="running"
                class="text-success" data-testid="take-into-solution" @click="run" />
  </template>
</template>
