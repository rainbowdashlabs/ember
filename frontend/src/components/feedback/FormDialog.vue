/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import HintIcon from '@/components/typography/HintIcon.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {Failure} from '@/util/failure'

/**
 * A dialog that takes a few values and does one thing with them: a title with an optional hint beside it, the
 * fields in the default slot, the failure of the last attempt, and a row of cancel and the action. The action stays
 * disabled while it runs and while the caller holds it back. Extra content below the fields, such as a summary,
 * goes into the default slot as well; nothing below the buttons.
 *
 * Attributes reach the modal underneath.
 */
defineOptions({inheritAttrs: false})

const open = defineModel<boolean>({required: true})

withDefaults(defineProps<{
  /** The heading of the dialog. */
  title: string
  /** An explanation shown beside the heading on demand. */
  hint?: string
  /** The label of the action, saving where left out. */
  submitLabel?: string
  /** The icon of the action. */
  submitIcon?: string[]
  /** Whether the action destroys or refuses something and wears the error colour. */
  danger?: boolean
  /** Whether the action is held back, such as while a field is not valid. */
  disabled?: boolean
  /** Whether the action is running. */
  running?: boolean
  /** Why the last attempt failed. */
  failure?: Failure | null
  /** The width of the dialog. */
  size?: 'sm' | 'md' | 'lg' | 'xl'
  /** Whether what the dialog works on is there; the body is left out until it is. */
  ready?: boolean
  /** The label of the button that closes the dialog, cancelling where left out. */
  cancelLabel?: string
  /** The test id of the action. */
  submitTestid?: string
}>(), {
  hint: undefined,
  submitLabel: undefined,
  submitIcon: () => ['fas', 'check'],
  danger: false,
  disabled: false,
  running: false,
  failure: null,
  size: 'md',
  ready: true,
  cancelLabel: undefined,
  submitTestid: undefined,
})

const emit = defineEmits<{
  submit: []
}>()

const {t} = useI18n()
</script>

<template>
  <Modal v-model="open" :size="size" v-bind="$attrs">
    <div v-if="ready" class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ title }}</SubHeader>
        <HintIcon v-if="hint" :text="hint"/>
      </div>
      <slot/>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ cancelLabel ?? t('common.cancel') }}</SecondaryButton>
        <ErrorButton v-if="danger" :icon="submitIcon" :disabled="running || disabled" :data-testid="submitTestid"
                     @click="emit('submit')">
          {{ submitLabel ?? t('common.save') }}
        </ErrorButton>
        <PrimaryButton v-else :icon="submitIcon" :disabled="running || disabled" :data-testid="submitTestid"
                       @click="emit('submit')">
          {{ submitLabel ?? t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
