/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {Failure} from '@/util/failure'
import SigningStepFrame from '../signingview/SigningStepFrame.vue'

/**
 * The witness has the device back and confirms that the guest signed the rental agreement in front of them. The
 * server asks the witness to confirm with their own account first, in the dialog every sensitive action uses.
 * Going back hands the device over again.
 */
defineProps<{
  name: string
  busy: boolean
  failure: Failure | null
  position: number
  total: number
}>()

defineEmits<{confirm: []; back: []}>()

const {t} = useI18n()
</script>

<template>
  <SigningStepFrame :title="t('signing.witness.confirm.heading')" :position="position" :total="total">
    <p class="font-medium" data-testid="witness-statement">{{ t('signing.witness.confirm.statement', {name}) }}</p>
    <p class="text-sm">{{ t('signing.witness.confirm.hint', {name}) }}</p>
    <FailureAlert :failure="failure"/>
    <template #actions>
      <ButtonRow pair>
        <SecondaryButton type="button" :disabled="busy" data-testid="signing-back" @click="$emit('back')">
          {{ t('signing.flow.back') }}
        </SecondaryButton>
        <PrimaryButton type="button" :icon="['fas', 'file-signature']" :disabled="busy" data-testid="witness-loan-sign"
                       @click="$emit('confirm')">
          {{ t('signing.witness.loan.sign') }}
        </PrimaryButton>
      </ButtonRow>
    </template>
  </SigningStepFrame>
</template>
