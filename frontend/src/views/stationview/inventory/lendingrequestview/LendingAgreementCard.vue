/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as lending from '@/api/lending'
import {AgreementSigningWay, LendingStatus, StationPermission, type LoanAgreementView} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {downloadAuthed} from '@/util/downloadAuthed'
import {formatDateTime} from '@/util/format'
import {showToast} from '@/util/toast'

/**
 * The rental agreement of a guest loan, compact beside the guest: a badge for whether the guest signed it, by link
 * or witnessed on site, or whether the gear waits for the signature before it is handed out, who signed and when,
 * and the PDF to download. Where the station set a template but nothing is drawn yet, a badge marks that and the
 * agreement can be drawn; once drawn and while the server allows it, it can be drawn again. A drawn agreement still
 * unsigned on an agreed or lent loan can be signed on site, in front of a reader who manages lending or signs for
 * others. A loan without an agreement shows nothing.
 */
const props = defineProps<{
  requestId: number
  /** Where the loan stands, which decides whether its agreement can be signed on site. */
  status?: LendingStatus
}>()

const {t} = useI18n()
const router = useRouter()
const {hasPermission} = useSession()

/** The states of a loan whose agreement a guest may sign. */
const SIGNABLE_STATES: readonly LendingStatus[] = [LendingStatus.APPROVED, LendingStatus.LENT]

const agreement = ref<LoanAgreementView | null>(null)

const {failure, reload} = useAsyncLoader(async (isCurrent) => {
  const read = await lending.getLoanAgreement(props.requestId)
  if (isCurrent()) agreement.value = read
})

const signature = computed(() => agreement.value?.signature ?? null)
const documentId = computed(() => agreement.value?.documentId ?? null)

const signableOnSite = computed(() => documentId.value != null && !signature.value
  && (props.status == null || SIGNABLE_STATES.includes(props.status))
  && (hasPermission(StationPermission.INVENTORY_LENDING_MANAGER) || hasPermission(StationPermission.DOCUMENT_SIGN_OTHERS)))

function signOnSite() {
  void router.push({name: 'station-signing-witness-loan', params: {loanId: props.requestId}})
}

const {run: download, failure: downloadFailure} = useAsyncAction(async () => {
  if (documentId.value != null) await downloadAuthed(lending.loanPaperworkFileUrl(props.requestId, documentId.value))
})

const {run: redraw, running: redrawing, failure: redrawFailure} = useAsyncAction(async () => {
  const first = documentId.value == null
  await lending.redrawLoanAgreement(props.requestId)
  await reload()
  showToast(t(first ? 'lendingGuest.agreement.drawn' : 'lendingGuest.agreement.redrawn'), 'success')
})
</script>

<template>
  <NeutralContainer v-if="agreement" class="mb-4 space-y-2" data-testid="lending-agreement-card">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <SubHeader>{{ t('lendingGuest.agreement.title') }}</SubHeader>
      <span class="inline-flex flex-wrap gap-1">
        <template v-if="signature">
          <SuccessBadge data-testid="lending-agreement-signed">
            <AppIcon :icon="['fas', 'file-signature']" class="mr-1"/>{{ t('lendingGuest.agreement.signed') }}
          </SuccessBadge>
          <SecondaryBadge :data-way="signature.way" data-testid="lending-agreement-way">
            <AppIcon :icon="['fas', signature.way === AgreementSigningWay.LINK ? 'link' : 'user-check']" class="mr-1"/>
            {{ t(`lendingGuest.agreement.way.${signature.way}`) }}
          </SecondaryBadge>
        </template>
        <template v-else>
          <SecondaryBadge v-if="documentId == null" data-testid="lending-agreement-not-drawn">
            <AppIcon :icon="['fas', 'file']" class="mr-1"/>{{ t('lendingGuest.agreement.notDrawn') }}
          </SecondaryBadge>
          <ErrorBadge v-if="agreement.requiredForHand" data-testid="lending-agreement-required">
            <AppIcon :icon="['fas', 'signature']" class="mr-1"/>{{ t('lendingGuest.agreement.requiredForHand') }}
          </ErrorBadge>
          <SecondaryBadge v-else-if="documentId != null" data-testid="lending-agreement-unsigned">{{ t('lendingGuest.agreement.unsigned') }}</SecondaryBadge>
        </template>
      </span>
    </div>
    <p v-if="agreement.title" class="text-sm font-medium">{{ agreement.title }}</p>
    <MutedText v-if="signature" tag="p" size="sm" data-testid="lending-agreement-signed-by">
      {{ t('lendingGuest.agreement.signedBy', {name: signature.signerName, time: formatDateTime(signature.signedAt)}) }}
    </MutedText>
    <FailureAlert :failure="downloadFailure ?? redrawFailure"/>
    <ButtonRow>
      <SecondaryButton v-if="documentId != null" :icon="['fas', 'download']" data-testid="lending-agreement-download" @click="download()">
        {{ t('lendingGuest.agreement.download') }}
      </SecondaryButton>
      <SecondaryButton v-if="agreement.canDraw" :icon="['fas', documentId == null ? 'file-circle-plus' : 'arrows-rotate']"
                       :disabled="redrawing" data-testid="lending-agreement-redraw" @click="redraw()">
        {{ t(documentId == null ? 'lendingGuest.agreement.draw' : 'lendingGuest.agreement.redraw') }}
      </SecondaryButton>
      <SecondaryButton v-if="signableOnSite" :icon="['fas', 'signature']" data-testid="lending-agreement-sign-on-site"
                       @click="signOnSite">
        {{ t('lendingGuest.agreement.signOnSite') }}
      </SecondaryButton>
    </ButtonRow>
  </NeutralContainer>
  <FailureAlert v-else :failure="failure" class="mb-4"/>
</template>
