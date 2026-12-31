/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import {mailProviderLabel} from '@/util/mailProviders'
import MailProviderNotice from './MailProviderNotice.vue'
import type {NotificationToggle, NotificationType, SettingsResponse} from '@/api/generated/schema'

const props = defineProps<{
  settings: SettingsResponse
  /** Whether this instance pushes, which is when the push column is shown. */
  pushAvailable?: boolean
}>()

const emit = defineEmits<{
  toggleEmailEnabled: []
  toggleApp: [type: string]
  toggleEmail: [type: string]
  toggleFeed: [type: string]
  togglePush: [type: string]
}>()

const {t} = useI18n()

interface NotifyRow {
  type: NotificationType
  label: string
  hint: string
}

const allRows: NotifyRow[] = [
  {type: 'NEW_NEWS', label: 'notifyNews', hint: 'notifyNewsHint'},
  {type: 'NEWS_COMMENT', label: 'notifyComments', hint: 'notifyCommentsHint'},
  {type: 'COMMENT_MENTION', label: 'notifyMentions', hint: 'notifyMentionsHint'},
  {type: 'NEW_EVENT', label: 'notifyEvents', hint: 'notifyEventsHint'},
  {type: 'EVENT_COMMENT', label: 'notifyEventComments', hint: 'notifyEventCommentsHint'},
  {type: 'EVENT_REGISTRATION_STATUS', label: 'notifyEventStatus', hint: 'notifyEventStatusHint'},
  {type: 'MEMBER_ADDED_TO_GROUP', label: 'notifyGroups', hint: 'notifyGroupsHint'},
  {type: 'PROFILE_FIELD_CHANGED', label: 'notifyProfile', hint: 'notifyProfileHint'},
  {type: 'PROFILE_FIELDS_CHANGED', label: 'notifyProfiles', hint: 'notifyProfilesHint'},
  {type: 'PROCUREMENT_REQUESTED', label: 'notifyProcurement', hint: 'notifyProcurementHint'},
  {type: 'PIECE_DAMAGED', label: 'notifyPieceDamaged', hint: 'notifyPieceDamagedHint'},
  {type: 'PIECE_LOST', label: 'notifyPieceLost', hint: 'notifyPieceLostHint'},
  {type: 'EXPIRY_REMINDER', label: 'notifyExpiry', hint: 'notifyExpiryHint'},
  {type: 'FINANCE_REIMBURSEMENT_SUBMITTED', label: 'notifyReimbursementSubmitted', hint: 'notifyReimbursementSubmittedHint'},
  {type: 'FINANCE_REIMBURSEMENT_ASSIGNED', label: 'notifyReimbursementAssigned', hint: 'notifyReimbursementAssignedHint'},
  {type: 'FINANCE_MEMBER_LEFT', label: 'notifyMemberLeft', hint: 'notifyMemberLeftHint'},
  {type: 'FINANCE_INVOICE_DUE', label: 'notifyInvoiceDue', hint: 'notifyInvoiceDueHint'},
  {type: 'FINANCE_INBOX_ARRIVED', label: 'notifyInboxArrived', hint: 'notifyInboxArrivedHint'},
]

/**
 * The rows for the types the server reported. The page sends back every type it switched, and the
 * server refuses a save naming one it does not know, so a row it did not report is never offered. The
 * server leaves out the types of a module the station switched off, so those go with the module.
 */
const notifyRows = computed(() => allRows.filter(row => row.type in props.settings.notifications))

/** What switching mail on agrees to: the address goes to every provider the mail may pass through. */
const consent = computed(() => {
  const names = props.settings.mailProviders
      .map(provider => `„${mailProviderLabel(provider, t('userSettings.mailProviderOwnServer'))}"`)
  if (names.length > 1) return t('userSettings.emailConsentMany', {providers: names.join(', ')})
  return t('userSettings.emailConsent', {provider: names[0] ?? `„${t('userSettings.mailProviderUnknown')}"`})
})

/**
 * Whether the station sends mail at all, through a provider of its own or one the instance shares with
 * it. Without one the mail switch and the mail column are left out, since nothing could be switched
 * there; the notice above shows why notifications do not arrive by mail.
 */
const sendsMail = computed(() => props.settings.mailConfigured)

/**
 * The grid of the type rows: one column for the app and the feed each, one more for mail where the
 * station sends mail and one for push where the instance pushes, so the toggles stay in line with their
 * headings. On a phone the name of a type takes a line of its own and the toggles sit below it in
 * equal columns, centred under their headings, since four toggles beside a name leave the name no room.
 */
const GRIDS: Readonly<Record<number, string>> = {
  2: 'grid-cols-2 justify-items-center sm:grid-cols-[1fr_auto_auto] sm:justify-items-stretch',
  3: 'grid-cols-3 justify-items-center sm:grid-cols-[1fr_auto_auto_auto] sm:justify-items-stretch',
  4: 'grid-cols-4 justify-items-center sm:grid-cols-[1fr_auto_auto_auto_auto] sm:justify-items-stretch',
}

const columns = computed(() => GRIDS[2 + (sendsMail.value ? 1 : 0) + (props.pushAvailable ? 1 : 0)])

function getToggle(type: string): NotificationToggle {
  return props.settings.notifications?.[type] ?? {app: true, email: true, feed: true, push: true}
}
</script>

<template>
  <MailProviderNotice v-if="sendsMail" :providers="settings.mailProviders"/>

  <NeutralContainer v-if="!sendsMail" class="text-sm text-(--text-muted) py-3" data-testid="mail-not-configured">
    {{ t('userSettings.mailNotConfigured') }}
  </NeutralContainer>

  <NeutralContainer v-if="sendsMail" class="space-y-4" data-testid="mail-switch">
    <SubHeader class="text-sm">{{ t('userSettings.emailTitle') }}</SubHeader>
    <div class="flex items-center justify-between">
      <div>
        <span class="text-sm font-medium">{{ t('userSettings.emailEnabled') }}</span>
        <p class="text-xs text-(--text-muted)">{{ t('userSettings.emailEnabledHint') }}</p>
        <p class="text-xs text-(--text-muted)">
          {{ consent }}
        </p>
      </div>
      <ToggleInput :model-value="settings.emailEnabled" @update:model-value="emit('toggleEmailEnabled')"/>
    </div>
  </NeutralContainer>

  <NeutralContainer data-onboarding="notifications.matrix" class="space-y-4">
    <SubHeader class="text-sm">{{ t('userSettings.notifications') }}</SubHeader>
    <p class="text-xs text-(--text-muted)">{{ t('userSettings.notificationsHint') }}</p>

    <div :class="columns" class="grid gap-x-4 items-center text-xs font-semibold text-(--text-muted) border-b border-(--border) pb-2">
      <span class="hidden sm:block"/>
      <span class="w-12 text-center">{{ t('userSettings.columnApp') }}</span>
      <span v-if="sendsMail" class="w-12 text-center">{{ t('userSettings.columnEmail') }}</span>
      <span class="w-12 text-center">{{ t('userSettings.columnFeed') }}</span>
      <span v-if="pushAvailable" class="w-12 text-center">{{ t('userSettings.columnPush') }}</span>
    </div>

    <div v-for="row in notifyRows" :key="row.type"
         :class="columns" class="grid gap-x-4 gap-y-1 items-center py-1">
      <div class="col-span-full justify-self-stretch sm:col-span-1 min-w-0 break-words">
        <span class="text-sm font-medium">{{ t(`userSettings.${row.label}`) }}</span>
        <p class="text-xs text-(--text-muted)">{{ t(`userSettings.${row.hint}`) }}</p>
      </div>
      <div class="w-12 flex justify-center">
        <ToggleInput :model-value="getToggle(row.type).app" @update:model-value="emit('toggleApp', row.type)"/>
      </div>
      <div v-if="sendsMail" class="w-12 flex justify-center">
        <ToggleInput :model-value="getToggle(row.type).email" :disabled="!settings.emailEnabled"
                     :data-testid="`email-toggle-${row.type}`"
                     @update:model-value="emit('toggleEmail', row.type)"/>
      </div>
      <div class="w-12 flex justify-center">
        <ToggleInput :model-value="getToggle(row.type).feed" @update:model-value="emit('toggleFeed', row.type)"/>
      </div>
      <div v-if="pushAvailable" class="w-12 flex justify-center">
        <ToggleInput :model-value="getToggle(row.type).push !== false" :disabled="!getToggle(row.type).app"
                     :data-testid="`push-toggle-${row.type}`"
                     @update:model-value="emit('togglePush', row.type)"/>
      </div>
    </div>
  </NeutralContainer>
</template>
