/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import {QuizTestStatus} from '@/api/quiz'
import type {QuizTestDetail} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import PrintSheetsModal from './PrintSheetsModal.vue'
import { quiz } from '@/api'

/**
 * The head of a test with its actions. Taking a running test and starting a draft are the buttons
 * that stay; the two exports look alike side by side and sit in the menu where their names can be
 * read, and closing the test comes last and coloured. A running test can also be printed as paper
 * sheets, blank or one per person.
 */
const props = defineProps<{
  test: QuizTestDetail['test']
  detail: QuizTestDetail | null
  canConfigure: boolean
  canReadResults: boolean
  members: MemberLike[]
}>()

const emit = defineEmits<{
  activate: []
  close: []
  printed: []
}>()

const { t } = useI18n()
const router = useRouter()
const showPrint = ref(false)

function take() {
  router.push({ name: 'quiz-test-take', params: { id: props.test.id } })
}

function edit() {
  router.push({ name: 'quiz-test-edit', params: { id: props.test.id } })
}
</script>

<template>
  <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
    <div class="space-y-1">
      <div class="flex items-center gap-2 flex-wrap">
        <SubHeader>{{ test.title }}</SubHeader>
        <SuccessBadge v-if="test.status === QuizTestStatus.ACTIVE">{{ t('quiz.tests.statusActive') }}</SuccessBadge>
        <ErrorBadge v-else-if="test.status === QuizTestStatus.CLOSED">{{ t('quiz.tests.statusClosed') }}</ErrorBadge>
        <SecondaryBadge v-else>{{ t('quiz.tests.statusDraft') }}</SecondaryBadge>
      </div>
      <p v-if="test.description" class="text-sm text-(--text-muted)">{{ test.description }}</p>
      <p v-if="canReadResults && detail" class="text-sm text-(--text-muted)">{{ detail.attemptCount }} {{ t('quiz.attemptCount') }}</p>
    </div>
    <ButtonRow align="end">
      <PrimaryButton v-if="test.status === QuizTestStatus.ACTIVE" :icon="['fas', 'play']" @click="take">
        {{ t('quiz.tests.takeTest') }}
      </PrimaryButton>
      <template v-if="canConfigure">
        <SuccessButton v-if="test.status === QuizTestStatus.DRAFT" @click="emit('activate')">
          {{ t('quiz.tests.activate') }}
        </SuccessButton>
        <ActionsMenu :label="t('common.actions')" test-id="test-actions">
          <DropdownMenuItem v-if="test.status === QuizTestStatus.DRAFT" :icon="['fas', 'pen']" @click="edit">
            {{ t('common.edit') }}
          </DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'file-lines']" @click="quiz.downloadQuestionPdf(test.id)">
            {{ t('quiz.tests.exportQuestions') }}
          </DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'file-lines']" @click="quiz.downloadSolutionPdf(test.id)">
            {{ t('quiz.tests.exportSolutions') }}
          </DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'qrcode']" data-testid="test-link-open" @click="router.push({ name: 'quiz-test-link', params: { id: test.id } })">
            {{ t('quiz.testLink.open') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="test.status === QuizTestStatus.ACTIVE" :icon="['fas', 'print']" @click="showPrint = true">
            {{ t('quiz.paper.printMenu') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="test.status === QuizTestStatus.ACTIVE" :icon="['fas', 'ban']" destructive
                            @click="emit('close')">
            {{ t('quiz.tests.close') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </template>
    </ButtonRow>
    <PrintSheetsModal v-if="canConfigure" v-model="showPrint" :test-id="test.id" :members="members" @printed="emit('printed')"/>
  </div>
</template>
