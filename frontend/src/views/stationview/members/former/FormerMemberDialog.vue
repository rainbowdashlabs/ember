/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import {FormerBlockKind, type FormerBlock, type FormerCheckReport} from '@/api/generated/schema'
import type {Failure} from '@/util/failure'
import FormerLeavingPoints from './FormerLeavingPoints.vue'

const {t} = useI18n()

/**
 * The question before a member is marked former. What keeps it from happening is listed instead of
 * the question; what stays open, such as open amounts or running reimbursements, is listed above the
 * question as a warning and never keeps it from happening.
 */
const show = defineModel<boolean>({required: true})

const props = defineProps<{
  memberName: string
  report: FormerCheckReport | null
  failure: Failure | null
  marking: boolean
}>()

const emit = defineEmits<{
  confirm: []
}>()

const blocked = computed(() => (props.report?.blocks.length ?? 0) > 0)

/** The sentence one reason not to mark the member former reads as. */
function blockText(block: FormerBlock): string {
  switch (block.kind) {
    case FormerBlockKind.INVENTORY:
      return t('memberDetail.formerBlockInventory', {count: block.count})
    case FormerBlockKind.ROLE:
      return t('memberDetail.formerBlockRole')
    case FormerBlockKind.ALREADY_FORMER:
      return t('memberDetail.formerBlockAlready')
  }
}
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('memberDetail.markFormerTitle') }}</SubHeader>
      <FailureAlert :failure="failure"/>
      <MutedText v-if="!report && !failure" tag="p">{{ t('common.loading') }}</MutedText>
      <template v-else-if="blocked">
        <p class="text-sm">{{ t('memberDetail.formerBlocked') }}</p>
        <ul class="list-disc list-inside text-sm text-error space-y-1">
          <li v-for="block in report?.blocks ?? []" :key="block.kind">{{ blockText(block) }}</li>
        </ul>
        <div class="flex justify-end">
          <SecondaryButton @click="show = false">{{ t('common.close') }}</SecondaryButton>
        </div>
      </template>
      <template v-else-if="report">
        <p class="text-sm">{{ t('memberDetail.markFormerConfirm', {name: memberName}) }}</p>
        <FormerLeavingPoints :points="report.points"/>
        <MutedText tag="p" class="text-xs">{{ t('memberDetail.markFormerHint') }}</MutedText>
        <ButtonRow pair align="end">
          <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
          <ErrorButton :disabled="marking" @click="emit('confirm')">
            {{ marking ? t('common.loading') : t('memberDetail.markFormer') }}
          </ErrorButton>
        </ButtonRow>
      </template>
    </div>
  </Modal>
</template>
