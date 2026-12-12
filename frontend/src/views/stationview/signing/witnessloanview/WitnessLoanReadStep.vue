/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {getWitnessedLoanAgreement} from '@/api/witnessSigning'
import type {WitnessedAgreement} from '@/api/generated/schema'
import SigningDocument from '../signingview/SigningDocument.vue'
import SigningStepFrame from '../signingview/SigningStepFrame.vue'

/**
 * The guest reads the rental agreement, ticks its statement and gives the name they sign under. They may also give
 * the device back without signing.
 */
const props = defineProps<{
  loanId: number
  agreement: WitnessedAgreement
  name: string
  position: number
  total: number
}>()

const confirmed = defineModel<boolean>('confirmed', {required: true})
const signerName = defineModel<string>('signerName', {required: true})

defineEmits<{next: []; giveBack: []}>()

const {t} = useI18n()
const boxId = useId()
const nameId = useId()

const ready = computed(() => confirmed.value && signerName.value.trim().length > 0)
</script>

<template>
  <SigningStepFrame :title="t('signing.witness.read.heading', {name})" :position="position" :total="total">
    <SigningDocument :field-id="props.loanId" :title="agreement.title" :file-name="`${agreement.title}.pdf`"
                     :load="getWitnessedLoanAgreement"/>
    <FieldLabel inline :for="boxId" class="cursor-pointer">
      <CheckboxInput :id="boxId" v-model="confirmed" data-testid="witness-loan-confirm"/>
      <span class="whitespace-pre-line">{{ agreement.statement }}</span>
    </FieldLabel>
    <div class="space-y-1">
      <FieldLabel :for="nameId">{{ t('publicRentalManage.agreement.name') }}</FieldLabel>
      <TextInput :id="nameId" v-model="signerName" autocomplete="off" class="w-full" data-testid="witness-loan-name"/>
      <MutedText tag="p" size="sm">{{ t('publicRentalManage.agreement.nameHelp') }}</MutedText>
    </div>
    <template #actions>
      <ButtonRow pair>
        <SecondaryButton type="button" data-testid="witness-give-back" @click="$emit('giveBack')">
          {{ t('signing.witness.read.giveBack') }}
        </SecondaryButton>
        <PrimaryButton type="button" :disabled="!ready" data-testid="signing-next" @click="$emit('next')">
          {{ t('signing.flow.next') }}
        </PrimaryButton>
      </ButtonRow>
    </template>
  </SigningStepFrame>
</template>
