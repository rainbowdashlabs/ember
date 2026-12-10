/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {WitnessedLoan} from '@/api/generated/schema'
import type {Failure} from '@/util/failure'
import {formatDate, formatDateTime} from '@/util/format'
import SigningStepFrame from '../signingview/SigningStepFrame.vue'

/**
 * What the witness sees before handing the device over: the guest, the days of the loan, the rental agreement with
 * its PDF to open, and whether it is signed already. The device is handed over only while the agreement can be
 * signed.
 */
const props = defineProps<{
  loan: WitnessedLoan
  position: number
  total: number
  /** What went wrong on the last attempt, such as an agreement drawn again meanwhile. */
  failure: Failure | null
  opening: boolean
}>()

defineEmits<{open: []; handOver: []}>()

const {t} = useI18n()

const days = computed(() => t('signing.witness.loan.days', {from: formatDate(props.loan.dateFrom), to: formatDate(props.loan.dateTo)}))
</script>

<template>
  <SigningStepFrame :title="t('signing.witness.loan.heading', {name: loan.borrowerName})" :position="position" :total="total">
    <MutedText tag="p" size="sm" data-testid="witness-loan-days">{{ days }}</MutedText>
    <FailureAlert :failure="failure"/>
    <Alert v-if="!loan.agreement" variant="info" data-testid="witness-loan-no-agreement">{{ t('signing.witness.loan.noAgreement') }}</Alert>
    <template v-else>
      <div class="flex flex-wrap items-center gap-2">
        <p class="font-medium" data-testid="witness-loan-title">{{ loan.agreement.title }}</p>
        <SuccessBadge v-if="loan.agreement.signedAt" data-testid="witness-loan-signed">
          <AppIcon :icon="['fas', 'file-signature']" class="mr-1"/>{{ t('signing.witness.loan.signed') }}
        </SuccessBadge>
      </div>
      <MutedText v-if="loan.agreement.signedAt" tag="p" size="sm" data-testid="witness-loan-signed-by">
        {{ t('signing.witness.loan.signedBy', {name: loan.agreement.signerName ?? '', time: formatDateTime(loan.agreement.signedAt)}) }}
      </MutedText>
      <MutedText v-else-if="!loan.canSign" tag="p" size="sm" data-testid="witness-loan-cannot-sign">
        {{ t('signing.witness.loan.cannotSign') }}
      </MutedText>
    </template>
    <template #actions>
      <ButtonRow v-if="loan.agreement">
        <SecondaryButton type="button" :icon="['fas', 'file-pdf']" :disabled="opening" data-testid="witness-loan-open"
                         @click="$emit('open')">
          {{ t('signing.witness.loan.open') }}
        </SecondaryButton>
        <PrimaryButton v-if="loan.canSign && !loan.agreement.signedAt" type="button" :icon="['fas', 'hand-holding']"
                       data-testid="witness-loan-hand-over" @click="$emit('handOver')">
          {{ t('signing.witness.loan.handOver') }}
        </PrimaryButton>
      </ButtonRow>
    </template>
  </SigningStepFrame>
</template>
