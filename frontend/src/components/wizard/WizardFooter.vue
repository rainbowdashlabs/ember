/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'

/**
 * The way forward and the way back, which is the same pair on every step of a wizard.
 *
 * <p>On the first step there is nothing to go back to, so that button cancels instead: a wizard
 * that can only be left through a corner cross is one people leave by reloading the page. On the
 * last step going on becomes finishing, under the label the wizard gives it.
 */
const props = defineProps<{
  /** Which step this is, counted from one, so the first can offer cancelling instead of going back. */
  position: number
  last: boolean
  canGoOn: boolean
  busy: boolean
  /** What finishing does, such as creating the thing or starting a movement. */
  finishLabel: string
  /** Whether finishing is not possible yet beyond being busy, such as without a preview. */
  finishDisabled?: boolean
}>()

const emit = defineEmits<{
  back: []
  cancel: []
  next: []
  finish: []
}>()

const {t} = useI18n()
</script>

<template>
  <ButtonRow pair align="end">
    <SecondaryButton v-if="props.position > 1" :disabled="props.busy" data-testid="wizard-back" @click="emit('back')">
      {{ t('wizard.back') }}
    </SecondaryButton>
    <SecondaryButton v-else data-testid="wizard-cancel" @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
    <PrimaryButton v-if="!props.last" :disabled="!props.canGoOn" data-testid="wizard-next" @click="emit('next')">
      {{ t('wizard.next') }}
    </PrimaryButton>
    <PrimaryButton
        v-else
        :disabled="props.busy || !props.canGoOn || props.finishDisabled"
        data-testid="wizard-finish"
        @click="emit('finish')"
    >
      {{ props.finishLabel }}
    </PrimaryButton>
  </ButtonRow>
</template>
