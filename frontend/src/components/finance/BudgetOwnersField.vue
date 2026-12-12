/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import type {RestrictionSelection} from '@/api/types'
import type {AudienceChoices} from './audienceChoices'

/**
 * Who owns a budget. Owners see it with everything below it, split it into parts, shift money between
 * the parts and name their owners, but never change the budget they own itself.
 */
const owners = defineModel<RestrictionSelection>({required: true})

defineProps<{
  choices: AudienceChoices
}>()

const {t} = useI18n()
</script>

<template>
  <LabelledField help-as-hint :label="t('finance.budgets.owners')" :help="t('finance.budgets.ownersHelp')">
    <RestrictionPicker v-model="owners" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                       show-members :empty-text="t('finance.setup.accounts.nobody')" data-testid="finance-budget-owners"/>
  </LabelledField>
</template>
