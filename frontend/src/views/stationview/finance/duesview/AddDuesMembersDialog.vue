/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesPlan} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {addDuesMembers} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {emptyRestriction} from '@/components/input/restriction'
import {useDialogForm} from '@/composables/useDialogForm'

/**
 * Adds members to a plan: everybody the choice takes in who owes nothing under the plan yet, at the plan's
 * amount or their group's lower one. Nobody chosen adds every current member still missing.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  plan: FinanceDuesPlan
  choices: AudienceChoices
  onAdded: () => Promise<void> | void
}>()

const {t} = useI18n()
const members = ref<RestrictionSelection>(emptyRestriction())

const {running, failure, run: add} = useDialogForm(open, () => {
  members.value = emptyRestriction()
}, () => addDuesMembers(props.plan.id, members.value), () => props.onAdded())
</script>

<template>
  <FormDialog v-model="open" :title="t('finance.dues.addMembers')" :hint="t('finance.dues.addMembersHint')" :submit-icon="['fas', 'user-plus']"
              :submit-label="t('finance.dues.add')" :failure="failure" :running="running" submit-testid="finance-dues-add-members-submit"
              @submit="add">
    <RestrictionPicker v-model="members" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                       show-members :empty-text="t('finance.dues.everybody')" data-testid="finance-dues-add-members"/>
  </FormDialog>
</template>
