/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import BaseContainer from '@/components/container/BaseContainer.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {useBreakpoint} from '@/composables/useBreakpoint'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useLeaveGuard} from '@/composables/useLeaveGuard'
import SetValueModal from './SetValueModal.vue'
import {memberDisplayName} from './useMemberData'
import type {MemberListConfig} from './useMemberListConfig'

/**
 * The bar held at the bottom of the list while values are edited: how much changed, saving and discarding it, and
 * the way out. Leaving the page with changes asks first.
 */
const props = defineProps<{
  config: MemberListConfig
}>()

const {t} = useI18n()
const router = useRouter()

const editing = props.config.editing
const settingValue = ref(false)
const {isMobile} = useBreakpoint()

/** Whether the table shows no column to write into. A phone picks the field itself and has no columns. */
const lacksColumns = computed(() => !isMobile.value && !props.config.showsWritableColumn.value)
const {askingToLeave, leaveAnyway} = useLeaveGuard(editing.dirty)

const {show: confirmingDiscard, request: requestDiscard, confirm: confirmDiscard} = useConfirmAction<number>({
  onConfirm: async () => editing.discard(),
})

function nameOf(memberId: number): string {
  const member = props.config.members.value.find(candidate => candidate.id === memberId)
  return member ? memberDisplayName(member) : `#${memberId}`
}

function leave() {
  const to = leaveAnyway()
  if (to) void router.push(to)
}
</script>

<template>
  <div class="sticky bottom-20 z-10" data-testid="value-edit-bar">
    <FailureAlert :failure="editing.failure.value" class="mb-2"/>
    <BaseContainer class="flex flex-wrap items-center justify-between gap-2 border-bg-light-accent bg-(--bg) shadow-lg dark:border-bg-dark-accent">
      <div class="min-w-0">
        <p class="text-sm font-medium" data-testid="value-edit-count">
          {{ editing.dirty.value
            ? t('membersList.edit.changed', {values: editing.changedValues.value, members: editing.changedMembers.value})
            : t('membersList.edit.unchanged') }}
        </p>
        <ul v-if="editing.turnedAway.value.length > 0" class="max-h-32 overflow-y-auto text-xs text-error" data-testid="value-edit-problems">
          <li v-for="entry in editing.turnedAway.value" :key="entry.key">
            {{ t('membersList.edit.problem', {member: nameOf(entry.memberId), field: entry.fieldName, reason: entry.reason}) }}
          </li>
        </ul>
        <MutedText v-if="lacksColumns" size="xs" tag="p">{{ t('membersList.edit.noColumn') }}</MutedText>
      </div>
      <ButtonRow align="end">
        <SecondaryButton v-if="lacksColumns" :icon="['fas', 'table-columns']" data-testid="value-edit-show-columns"
                         @click="config.showWritableColumns">
          {{ t('membersList.edit.showColumns') }}
        </SecondaryButton>
        <SecondaryButton v-if="editing.ticked.value.size > 0" :icon="['fas', 'pen-to-square']" data-testid="value-set-open"
                         @click="settingValue = true">
          {{ t('membersList.edit.setOpen', {count: editing.ticked.value.size}) }}
        </SecondaryButton>
        <SecondaryButton v-if="editing.ticked.value.size > 0" data-testid="value-untick" @click="editing.untickAll">
          {{ t('membersList.edit.untick') }}
        </SecondaryButton>
        <SecondaryButton v-if="editing.dirty.value" :disabled="editing.saving.value" :icon="['fas', 'xmark']"
                         data-testid="value-edit-discard" @click="requestDiscard(editing.changedValues.value)">
          {{ t('membersList.edit.discard') }}
        </SecondaryButton>
        <SecondaryButton v-else data-testid="value-edit-done" @click="editing.stop">{{ t('membersList.edit.done') }}</SecondaryButton>
        <PrimaryButton :disabled="!editing.dirty.value || editing.saving.value" :icon="['fas', 'floppy-disk']"
                       data-testid="value-edit-save" @click="editing.save">
          {{ editing.saving.value ? t('common.loading') : t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </BaseContainer>

    <SetValueModal v-model="settingValue" :config="config"/>
    <ConfirmDeleteModal
        v-model="confirmingDiscard"
        :confirm-label="t('membersList.edit.discard')"
        :message="t('membersList.edit.discardConfirm')"
        @confirm="confirmDiscard"/>
    <ConfirmDeleteModal
        v-model="askingToLeave"
        :confirm-label="t('forms.leaveAnyway')"
        :message="t('membersList.edit.leaveUnsaved')"
        data-confirm-always
        @confirm="leave"/>
  </div>
</template>
