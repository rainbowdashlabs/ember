/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {
    StatementAction,
    StatementStatus,
    type FinanceCategory,
    type FinanceFund,
    type FinanceStatementView,
    type FinanceStatementLineView,
} from '@/api/generated/schema'
import {localFinanceSource, partnerFinanceSource} from '@/components/finance/financeSource'
import {choiceOf, decisionsOf, type StatementChoice} from '@/components/finance/statements'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import StatementActions from './statementview/StatementActions.vue'
import StatementLineCard from './statementview/StatementLineCard.vue'

/**
 * The review of a bank statement for the bookkeepers of its account. Every open line starts with what the
 * server suggests and can be changed; confirming books, matches, pays and leaves out every line whose choice is
 * complete, all at once, and lines still lacking something stay for later. A statement none of whose lines is
 * confirmed can be thrown away. A done statement shows its lines read-only, each booked or matched one leading to
 * its booking and to the invoice or dues it paid, and keeps the way back to the account. The match of a confirmed
 * line can be undone after a question that shows what goes with it, which puts the line back into review. Opened
 * at the address of one line, the page scrolls to it. A statement of an account a partner station shares is
 * reviewed the same way, at the station keeping it, with its categories and the open claims it offers, which come
 * with every reload.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const statementId = computed(() => Number(route.params.id))
const source = computed(() => route.params.stationUid
  ? partnerFinanceSource(String(route.params.stationUid), String(route.params.accountUid))
  : localFinanceSource())

const view = ref<FinanceStatementView | null>(null)
const categories = ref<FinanceCategory[]>([])
const choices = ref(new Map<number, StatementChoice>())

function take(loaded: FinanceStatementView) {
  view.value = loaded
  const next = new Map<number, StatementChoice>()
  for (const line of loaded.lines) {
    if (line.line.outcome === null) next.set(line.line.id, choices.value.get(line.line.id) ?? choiceOf(line))
  }
  choices.value = next
}

const funds = ref<FinanceFund[]>([])

const {loading, failure} = useAsyncLoader(async () => {
  const from = source.value
  const loaded = await from.statement(statementId.value)
  const accountId = loaded.statement.accountId
  const [loadedCategories, loadedFunds] = await Promise.all([from.categories(), from.funds(accountId).catch(() => [])])
  categories.value = loadedCategories
  funds.value = loadedFunds
  take(loaded)
})

/** Scrolls once to the line the address names, as a link from a booking does, once the lines are on the page. */
const revealed = ref(false)
watch([view, loading], () => {
  const hash = route.hash ?? ''
  if (revealed.value || loading.value || !view.value || !hash.startsWith('#statement-line-')) return
  const element = document.getElementById(hash.slice(1))
  if (!element) return
  revealed.value = true
  element.scrollIntoView?.({behavior: 'smooth', block: 'center'})
}, {flush: 'post'})

const decisions = computed(() => view.value ? decisionsOf(view.value.lines, choices.value) : [])
const anyConfirmed = computed(() => view.value?.lines.some(line => line.line.outcome !== null) ?? false)
const done = computed(() => view.value?.statement.status === StatementStatus.DONE)

const {running, failure: confirmFailure, run: confirm} = useAsyncAction(async () => {
  take(await source.value.confirmStatement(statementId.value, decisions.value))
})

const unmatchRunning = ref(false)
const {show: unmatchOpen, target: unmatching, request: requestUnmatch, confirm: confirmUnmatch, failure: unmatchFailure} =
  useConfirmAction<FinanceStatementLineView>({
    onConfirm: async line => {
      unmatchRunning.value = true
      try {
        take(await source.value.unmatchStatementLine(statementId.value, line.line.id))
      } finally {
        unmatchRunning.value = false
      }
    },
  })
const unmatchMessage = computed(() => {
  const outcome = unmatching.value?.line.outcome
  return outcome ? t(`finance.statements.unmatchConfirm.${outcome}`) : ''
})

const {show: discardOpen, requestDelete, confirm: confirmDiscard, failure: discardFailure} = useConfirmDelete<number>({
  onDelete: id => source.value.removeStatement(id),
  onSuccess: async () => { await router.push(source.value.accountHref(view.value?.statement.accountId ?? 0)) },
})

/** The claims the other open lines already pay, which a line is not offered again. */
function takenBesides(lineId: number): number[] {
  return [...choices.value.entries()]
    .filter(([id, choice]) => id !== lineId && choice.action === StatementAction.SETTLE && choice.claimId !== null)
    .map(([, choice]) => choice.claimId as number)
}

function setChoice(lineId: number, next: StatementChoice | undefined) {
  if (!next) return
  const updated = new Map(choices.value)
  updated.set(lineId, next)
  choices.value = updated
}
</script>

<template>
  <ViewContent :title="view?.statement.fileName || t('pages.finance-statement.title')" :subtitle="t('pages.finance-statement.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view" class="space-y-4">
        <Alert v-if="view.statement.knownLines > 0" variant="info" data-testid="finance-statement-known">
          {{ t('finance.statements.knownLines', {count: view.statement.knownLines}) }}
        </Alert>
        <Alert v-if="done" variant="success" data-testid="finance-statement-done">{{ t('finance.statements.done') }}</Alert>
        <StatementActions :done="done" :account-id="view.statement.accountId" :account-href="source.accountHref(view.statement.accountId)" :count="decisions.length" :running="running"
                          :discardable="!anyConfirmed" @confirm="confirm" @discard="requestDelete(view.statement.id)"/>
        <FailureAlert :failure="confirmFailure ?? unmatchFailure ?? discardFailure"/>
        <StatementLineCard v-for="line in view.lines" :key="line.line.id" :model-value="choices.get(line.line.id)" :view="line"
                           :categories="categories" :claims="view.openClaims" :taken-claims="takenBesides(line.line.id)" :funds="funds" :unmatching="unmatchRunning" :source="source"
                           @update:model-value="next => setChoice(line.line.id, next)" @unmatch="requestUnmatch"/>
      </div>
    </AsyncSection>
    <ConfirmDeleteModal v-model="unmatchOpen" :title="t('finance.statements.unmatch')" :message="unmatchMessage" :confirm-label="t('finance.statements.unmatch')"
                        :confirm-icon="['fas', 'link-slash']" confirm-test-id="finance-statement-unmatch-confirm" @confirm="confirmUnmatch"/>
    <ConfirmDeleteModal v-model="discardOpen" :message="t('finance.statements.discardConfirm')" confirm-test-id="finance-statement-discard-confirm"
                        @confirm="confirmDiscard"/>
  </ViewContent>
</template>
