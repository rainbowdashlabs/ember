/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import {StationPermission, type PaperSheetSummary} from '@/api/generated/schema'
import SubHeader from '@/components/typography/SubHeader.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import type {MemberLike} from '@/components/input/select/memberOption'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useDataTable} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import PaperSheetTable from './papersheetlist/PaperSheetTable.vue'
import {paperSheetColumns} from './papersheetlist/paperSheetColumns'

/**
 * The paper sheets printed of a test, for whoever reviews it: which are still open, which were
 * entered and which were voided. Whoever configures the test may void an open sheet after a
 * question. The list reads again whenever `reloadKey` changes, which printing more sheets does.
 */
const props = defineProps<{
  testId: number
  members: MemberLike[]
  reloadKey: number
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const canReview = computed(() => hasPermission(StationPermission.TEST_REVIEW))
const canConfigure = computed(() => hasPermission(StationPermission.TEST_CONFIGURE))
const sheets = ref<PaperSheetSummary[]>([])

function nameOf(memberId: number): string {
  const member = props.members.find(candidate => candidate.id === memberId)
  return member?.name ?? member?.email ?? `#${memberId}`
}

const table = useDataTable<PaperSheetSummary>({
  id: 'quiz-paper-sheets',
  rows: sheets,
  columns: () => paperSheetColumns(t, nameOf),
  rowKey: sheet => sheet.code,
})

const {loading, failure, reload} = useAsyncLoader(async isCurrent => {
  const loaded = await quiz.listPaperSheets(props.testId)
  if (isCurrent()) sheets.value = loaded
}, {autoLoad: canReview.value})

const voiding = useConfirmAction<PaperSheetSummary>({
  onConfirm: sheet => quiz.voidPaperSheet(sheet.code),
  onSuccess: () => reload(),
  failure,
})

watch(() => props.reloadKey, () => { if (canReview.value) void reload() })
</script>

<template>
  <section v-if="canReview" class="space-y-3" data-testid="paper-sheet-list">
    <SubHeader>{{ t('quiz.paperSheets.title') }}</SubHeader>
    <FailureAlert :failure="failure"/>
    <Spinner v-if="loading"/>
    <PaperSheetTable v-else :table="table" :test-id="testId" :can-configure="canConfigure" @void="voiding.request"/>
    <ConfirmDeleteModal
        v-model="voiding.show.value"
        :title="t('quiz.paperSheets.voidTitle')"
        :message="t('quiz.paperSheets.voidMessage', {code: voiding.target.value?.code ?? ''})"
        :confirm-label="t('quiz.paperSheets.voidConfirm')"
        :confirm-icon="['fas', 'ban']"
        @confirm="voiding.confirm"
    />
  </section>
</template>
