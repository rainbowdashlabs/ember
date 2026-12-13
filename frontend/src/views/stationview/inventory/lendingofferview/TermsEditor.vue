/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import LinkButton from '@/components/button/LinkButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {LendingAudience, LendingTerms} from '@/api/generated/schema'
import type {ShareTarget} from '@/api/lending'
import * as termsApi from '@/api/lendingTerms'
import {useAsyncAction} from '@/composables/useAsyncAction'
import TermsFields from './TermsFields.vue'
import {priceText} from '@/components/lending/linePrice'
import {formatCents} from '@/util/price'
import {changeOf, draftOf, type TermsDraft} from './termsDraft'

/**
 * The terms a product, a kind or a piece is lent on at the level of the members or the public: its prices per day,
 * weekend, week and loan, a note, the most one request may ask for, the longest a loan may last and the deposit one
 * piece asks.
 * Shown as one line, edited in place.
 */
const props = defineProps<{
  target: ShareTarget
  targetId: number
  targetName: string
  audience: LendingAudience
  terms?: LendingTerms
  /** The terms of the row above that the row lends on while it has none of its own. */
  inherited?: LendingTerms
  /** Whether the terms are only shown, as in the help centre. */
  readonly?: boolean
  /** Whether the fields open right away, as when a price is added from the row. */
  startEditing?: boolean
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()
const open = ref(false)
const draft = ref<TermsDraft>(draftOf(undefined))

function describe(terms: LendingTerms | undefined): string {
  const parts = [priceText(terms?.price, unit => t(`lendingOffer.unit.${unit}`))]
  if (terms?.maxPerRequest != null) parts.push(t('lendingOffer.terms.maxShort', {count: terms.maxPerRequest}))
  if (terms?.longestDays != null) parts.push(t('lendingOffer.terms.longestShort', {count: terms.longestDays}))
  if (terms?.depositCents != null) parts.push(t('lendingOffer.terms.depositShort', {amount: formatCents(terms.depositCents)}))
  if (terms?.price.note) parts.push(terms.price.note)
  return parts.filter(Boolean).join(' · ')
}

const summary = computed(() => {
  if (props.terms) return describe(props.terms) || t('lendingOffer.terms.none')
  const inherited = describe(props.inherited)
  return inherited ? t('lendingOffer.terms.inherited', {terms: inherited}) : t('lendingOffer.terms.none')
})

function edit() {
  draft.value = draftOf(props.terms)
  open.value = true
}

watch(() => props.startEditing, starts => {
  if (starts && !props.readonly) edit()
}, {immediate: true})

const {run: save, running: saving, failure: saveFailure} = useAsyncAction(async () => {
  await termsApi.setTerms(props.target, props.targetId, props.audience, changeOf(draft.value))
  open.value = false
  emit('changed')
})

const {run: remove, running: removing, failure: removeFailure} = useAsyncAction(async () => {
  await termsApi.removeTerms(props.target, props.targetId, props.audience)
  open.value = false
  emit('changed')
})
</script>

<template>
  <div class="basis-full space-y-2" data-testid="lending-terms">
    <div class="flex flex-wrap items-center gap-2 text-sm">
      <MutedText data-testid="lending-terms-summary">{{ summary }}</MutedText>
      <LinkButton v-if="!readonly && !open" :aria-label="t('lendingOffer.terms.editFor', {name: targetName})" data-testid="lending-terms-edit"
                  @click="edit">
        {{ t('lendingOffer.terms.edit') }}
      </LinkButton>
    </div>
    <div v-if="open" class="space-y-2 rounded-theme border border-(--border) p-3">
      <TermsFields v-model="draft" :disabled="saving || removing"/>
      <FailureAlert :failure="saveFailure ?? removeFailure"/>
      <ButtonRow align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <ErrorButton v-if="terms" :disabled="saving || removing" data-confirm-always data-testid="lending-terms-remove" @click="remove()">
          {{ t('lendingOffer.terms.remove') }}
        </ErrorButton>
        <PrimaryButton :disabled="saving || removing" data-testid="lending-terms-save" @click="save()">
          {{ t('lendingOffer.terms.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </div>
</template>
