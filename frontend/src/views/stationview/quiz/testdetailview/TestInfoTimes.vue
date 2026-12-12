/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import DateTimeRangeInput from '@/components/input/datetime/DateTimeRangeInput.vue'
import {QuizTestStatus} from '@/api/quiz'
import type {QuizTestDetail} from '@/api/generated/schema'
import { formatDateTime } from '@/util/format'
import MutedText from '@/components/typography/MutedText.vue'

const editStartAt = defineModel<string>('editStartAt', {required: true})
const editEndAt = defineModel<string>('editEndAt', {required: true})

defineProps<{
  test: QuizTestDetail['test']
  canConfigure: boolean
}>()

const emit = defineEmits<{
  'mark-dirty': []
}>()

const { t } = useI18n()

</script>

<template>
  <DateTimeRangeInput
      v-if="canConfigure && test.status !== QuizTestStatus.CLOSED"
      v-model:start="editStartAt"
      v-model:end="editEndAt"
      :start-label="t('quiz.tests.startAt')"
      :end-label="t('quiz.tests.endAt')"
      class="sm:col-span-2"
      test-id="test-period"
      @update:start="emit('mark-dirty')"
      @update:end="emit('mark-dirty')"
  />
  <template v-else>
    <div>
      <MutedText class="block">{{ t('quiz.tests.startAt') }}</MutedText>
      <span>{{ formatDateTime(test.startAt) || '-' }}</span>
    </div>
    <div>
      <MutedText class="block">{{ t('quiz.tests.endAt') }}</MutedText>
      <span>{{ formatDateTime(test.endAt) || '-' }}</span>
    </div>
  </template>
</template>
