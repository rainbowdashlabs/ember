/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import type {Counterparty, MemberCompletion} from '@/api/generated/schema'
import PayeeFields from './PayeeFields.vue'
import type {RecipientDraft} from './financeDocuments'

/**
 * Whom an invoice or a donation receipt goes to: a member, an address book entry or a typed name, with the
 * postal address it prints and the e-mail address it is mailed to. Left empty, the address book's address and
 * the member's or the entry's e-mail address are taken.
 */
const draft = defineModel<RecipientDraft>({required: true})

defineProps<{
  members: readonly MemberCompletion[]
  counterparties: readonly Counterparty[]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-4">
    <PayeeFields v-model="draft" :members="members" :counterparties="counterparties"/>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField help-as-hint :label="t('finance.documents.address')" :help="t('finance.documents.addressHelp')" hint>
        <TextAreaInput v-model="draft.address" :rows="3" maxlength="500" data-testid="finance-document-address"/>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.documents.email')" :help="t('finance.documents.emailHelp')" hint>
        <TextInput v-model="draft.email" type="email" maxlength="254" data-testid="finance-document-email"/>
      </LabelledField>
    </div>
  </div>
</template>
