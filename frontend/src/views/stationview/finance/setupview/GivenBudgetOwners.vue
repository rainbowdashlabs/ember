/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {FinanceGivenBudgetSetup} from '@/api/generated/schema'
import {setGivenBudgetOwners} from '@/api/financeFederation'
import {toRestriction} from '@/components/input/restriction'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {useAsyncAction} from '@/composables/useAsyncAction'

/** Who of this station owns a budget a partner station gives to it. Naming nobody makes nobody its owner. */
const props = defineProps<{
  setup: FinanceGivenBudgetSetup
  choices: AudienceChoices
}>()

const {t} = useI18n()
const owners = ref(toRestriction(props.setup.owners))

watch(() => props.setup, setup => { owners.value = toRestriction(setup.owners) })

const {running, failure, run: save} = useAsyncAction(async () => {
  await setGivenBudgetOwners(props.setup.id, owners.value)
})
</script>

<template>
  <NeutralContainer class="space-y-3" :data-testid="`finance-given-budget-${setup.id}`">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <span class="font-semibold">{{ setup.name }}</span>
      <MutedText tag="span" size="sm">{{ t('finance.federation.sharedBy', {station: setup.stationName}) }}</MutedText>
    </div>
    <LabelledField :label="t('finance.federation.owners')">
      <RestrictionPicker v-model="owners" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.setup.accounts.nobody')" :data-testid="`finance-given-owners-${setup.id}`"/>
    </LabelledField>
    <FailureAlert :failure="failure"/>
    <div class="flex justify-end">
      <PrimaryButton :icon="['fas', 'floppy-disk']" :disabled="running" :data-testid="`finance-given-save-${setup.id}`" @click="save">
        {{ t('finance.federation.save') }}
      </PrimaryButton>
    </div>
  </NeutralContainer>
</template>
