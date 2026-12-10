/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {onMounted, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import type {AgreementSignature} from '@/api/generated/schema'
import {formatDateTime} from '@/util/format'

/**
 * The end of a rental agreement signed in front of the witness: it is sealed and filed with the loan, and the way
 * leads back to the loan.
 */
defineProps<{
  signature: AgreementSignature
}>()

defineEmits<{back: []}>()

const {t} = useI18n()
const headingId = useId()

onMounted(() => document.getElementById(headingId)?.focus())
</script>

<template>
  <SuccessContainer class="max-w-3xl space-y-3" data-testid="witness-loan-done">
    <SectionHeader :id="headingId" tabindex="-1" class="focus:outline-none">
      {{ t('signing.witness.done.heading', {name: signature.signerName}) }}
    </SectionHeader>
    <p>{{ t('signing.witness.loan.doneHint', {time: formatDateTime(signature.signedAt)}) }}</p>
    <ButtonRow>
      <PrimaryButton type="button" :icon="['fas', 'chevron-left']" data-testid="witness-loan-back" @click="$emit('back')">
        {{ t('signing.witness.loan.backToLoan') }}
      </PrimaryButton>
    </ButtonRow>
  </SuccessContainer>
</template>
