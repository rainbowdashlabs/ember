/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {getWitnessedLoan, getWitnessedLoanAgreement, signWitnessedLoan} from '@/api/witnessSigning'
import type {AgreementSignature, WitnessedLoan} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {useSession} from '@/composables/useSession'
import {presentDocument} from '@/util/documentView'
import type {Failure} from '@/util/failure'
import {draftBase64, type SignatureDraft} from '@/util/signatureDraft'
import {describeSigningFailure} from '../signingview/signingFailure'
import WitnessHandedOver from '../witnessview/WitnessHandedOver.vue'
import WitnessHandOverStep from '../witnessview/WitnessHandOverStep.vue'
import WitnessDrawStep from '../witnessview/WitnessDrawStep.vue'
import WitnessTakeBackStep from '../witnessview/WitnessTakeBackStep.vue'
import WitnessLoanOverview from './WitnessLoanOverview.vue'
import WitnessLoanReadStep from './WitnessLoanReadStep.vue'
import WitnessLoanConfirmStep from './WitnessLoanConfirmStep.vue'
import WitnessLoanDone from './WitnessLoanDone.vue'
import {loanHandedOver, loanStepPosition, WITNESS_LOAN_STEPS, type WitnessLoanStep} from './witnessLoanFlow'

/**
 * A guest signs the rental agreement of their loan on site, in front of the witness: the witness looks at the loan
 * and its agreement, hands the device over, the guest reads, ticks the statement, gives their name and draws, hands
 * the device back, and the witness confirms. The server asks the witness for a fresh confirmation of their own
 * before it keeps the signature.
 *
 * <p>The signature names the agreement the guest read. Where the station drew it again meanwhile, the refusal is
 * shown on the overview and the new agreement is read, with its statement to tick and the signature to draw afresh.
 * While the guest holds the device, nothing of the witness's own is reachable ({@link WitnessHandedOver}).
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const routes = useInventoryRoutes()
const {fullName} = useSession()

/** The refusal when the agreement was drawn again after it was loaded. */
const AGREEMENT_REDRAWN = 'X-225'

const loanId = Number(route.params.loanId)
const total = WITNESS_LOAN_STEPS.length

const loan = ref<WitnessedLoan | null>(null)
const step = ref<WitnessLoanStep>('overview')
const confirmed = ref(false)
const signerName = ref('')
const draft = ref<SignatureDraft | null>(null)
const abandoned = ref(false)
const signature = ref<AgreementSignature | null>(null)
const signFailure = ref<Failure | null>(null)
const signing = ref(false)
const announcement = ref('')

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const read = await getWitnessedLoan(loanId)
  if (!isCurrent()) return
  loan.value = read
  if (!signerName.value) signerName.value = read.borrowerName
})

/** The guest at the head of the page, with the plain wording while the loan loads. */
const pageTitle = computed(() => (loan.value
  ? t('pages.station-signing-witness-loan.titleNamed', {name: loan.value.borrowerName})
  : t('pages.station-signing-witness-loan.title')))

const position = computed(() => loanStepPosition(step.value))
const guestName = computed(() => signerName.value.trim() || loan.value?.borrowerName || '')

watch(step, current => {
  announcement.value = t('signing.flow.announce', {position: loanStepPosition(current), total, step: t(`signing.witness.loan.stepName.${current}`)})
})

const {run: open, running: opening, failure: openFailure} = useAsyncAction(async () => {
  const title = loan.value?.agreement?.title ?? t('signing.flow.untitled')
  await presentDocument(await getWitnessedLoanAgreement(loanId), `${title}.pdf`, 'application/pdf')
})

function handOver() {
  signFailure.value = null
  abandoned.value = false
  step.value = 'handOver'
}

function giveBack() {
  abandoned.value = true
  step.value = 'takeBack'
}

function takenBack() {
  step.value = abandoned.value ? 'overview' : 'confirm'
}

/** Starts the agreement afresh after it was drawn again: ticked and drawn for the old one counts for nothing. */
async function startOver() {
  confirmed.value = false
  draft.value = null
  step.value = 'overview'
  await reload()
}

async function sign() {
  const agreement = loan.value?.agreement
  if (signing.value || !agreement || !draft.value) return
  signing.value = true
  signFailure.value = null
  try {
    signature.value = await signWitnessedLoan(loanId, {
      documentId: agreement.documentId,
      signerName: signerName.value.trim(),
      confirmed: confirmed.value,
      picture: draftBase64(draft.value),
    })
    announcement.value = t('signing.announce.signed')
  } catch (e) {
    signFailure.value = describeSigningFailure(e, t)
    if (signFailure.value.code === AGREEMENT_REDRAWN) await startOver()
  } finally {
    signing.value = false
  }
}

function backToLoan() {
  void router.push({name: routes.lendingRequest ?? 'inventory-lending-request', params: {id: loanId}})
}
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.station-signing-witness-loan.subtitle')">
    <p class="sr-only" role="status" aria-live="polite" data-testid="witness-announcement">{{ announcement }}</p>
    <Spinner v-if="loading && !loan"/>
    <FailureAlert v-else-if="failure && !loan" :failure="failure"/>
    <WitnessLoanDone v-else-if="signature" :signature="signature" @back="backToLoan"/>
    <template v-else-if="loan">
      <WitnessHandedOver v-if="loanHandedOver(step) && loan.agreement" :label="t('signing.witness.handOver.heading', {name: loan.borrowerName})">
        <WitnessHandOverStep v-if="step === 'handOver'" :name="loan.borrowerName" :position="position" :total="total"
                             @next="step = 'read'"/>
        <WitnessLoanReadStep v-else-if="step === 'read'" v-model:confirmed="confirmed" v-model:signer-name="signerName"
                             :loan-id="loanId" :agreement="loan.agreement" :name="loan.borrowerName" :position="position"
                             :total="total" @next="step = 'draw'" @give-back="giveBack"/>
        <WitnessDrawStep v-else-if="step === 'draw'" v-model="draft" :name="guestName" :position="position" :total="total"
                         @next="step = 'takeBack'" @back="step = 'read'"/>
        <WitnessTakeBackStep v-else :witness="fullName()" :abandoned="abandoned" :position="position" :total="total"
                             @next="takenBack"/>
      </WitnessHandedOver>
      <WitnessLoanConfirmStep v-else-if="step === 'confirm'" :name="guestName" :busy="signing" :failure="signFailure"
                              :position="position" :total="total" @confirm="sign" @back="step = 'handOver'"/>
      <WitnessLoanOverview v-else :loan="loan" :failure="signFailure ?? openFailure" :opening="opening" :position="position"
                           :total="total" @open="open()" @hand-over="handOver"/>
    </template>
  </ViewContent>
</template>
