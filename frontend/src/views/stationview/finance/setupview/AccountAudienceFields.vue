/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import type {RestrictionSelection} from '@/api/types'
import {namesNobody} from './accountDraft'
import type {AudienceChoices} from '@/components/finance/audienceChoices'

/**
 * Who keeps the books of an account and who only reads it. Holding the finance permission reaches
 * neither: whoever sets an account up and wants to see it names themselves too, which the hint
 * under the fields points out, and a warning shows while the account names nobody at all. An account
 * open to the members is read by every member of the station as a viewer, which is never the public.
 */
const bookkeepers = defineModel<RestrictionSelection>('bookkeepers', {required: true})
const viewers = defineModel<RestrictionSelection>('viewers', {required: true})
const openToMembers = defineModel<boolean>('openToMembers', {required: true})

defineProps<{
  choices: AudienceChoices
}>()

const {t} = useI18n()
const nobody = computed(() => !openToMembers.value && namesNobody({bookkeepers: bookkeepers.value, viewers: viewers.value}))
</script>

<template>
  <div class="space-y-4">
    <LabelledField help-as-hint :label="t('finance.setup.accounts.bookkeepers')" :help="t('finance.setup.accounts.bookkeepersHelp')">
      <RestrictionPicker v-model="bookkeepers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.setup.accounts.nobody')" data-testid="finance-account-bookkeepers"/>
    </LabelledField>
    <LabelledField help-as-hint :label="t('finance.setup.accounts.viewers')" :help="t('finance.setup.accounts.viewersHelp')">
      <RestrictionPicker v-model="viewers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.setup.accounts.nobody')" data-testid="finance-account-viewers"/>
    </LabelledField>
    <ToggleSetting v-model="openToMembers" :label="t('finance.setup.accounts.openToMembers')"
                   :hint="t('finance.setup.accounts.openToMembersHint')" data-testid="finance-account-open"/>
    <Alert v-if="nobody" variant="error" data-testid="finance-account-nobody">{{ t('finance.setup.accounts.nobodyWarning') }}</Alert>
    <Alert v-else variant="info">{{ t('finance.setup.accounts.selfHint') }}</Alert>
  </div>
</template>
