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
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {FinanceShareLevel, type FinanceSharedAccountSetup} from '@/api/generated/schema'
import {setSharedAccountRoles} from '@/api/financeFederation'
import {toRestriction} from '@/components/input/restriction'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Who of this station reaches an account a partner station shares: who keeps its books, offered only where it
 * is shared to keep the books, and who reads it. Naming nobody gives nobody access.
 */
const props = defineProps<{
  setup: FinanceSharedAccountSetup
  choices: AudienceChoices
}>()

const {t} = useI18n()
const bookkeepers = ref(toRestriction(props.setup.bookkeepers))
const viewers = ref(toRestriction(props.setup.viewers))

watch(() => props.setup, setup => {
  bookkeepers.value = toRestriction(setup.bookkeepers)
  viewers.value = toRestriction(setup.viewers)
})

const {running, failure, run: save} = useAsyncAction(async () => {
  await setSharedAccountRoles(props.setup.id, bookkeepers.value, viewers.value)
})
</script>

<template>
  <NeutralContainer class="space-y-3" :data-testid="`finance-shared-account-${setup.id}`">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <span class="font-semibold">{{ setup.name }}</span>
      <MutedText tag="span" size="sm">{{ t('finance.federation.sharedBy', {station: setup.stationName}) }}</MutedText>
    </div>
    <SecondaryBadge v-if="setup.level === FinanceShareLevel.VIEWER">{{ t('finance.federation.readOnly') }}</SecondaryBadge>
    <LabelledField v-if="setup.level === FinanceShareLevel.MANAGER" :label="t('finance.federation.bookkeepers')">
      <RestrictionPicker v-model="bookkeepers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.setup.accounts.nobody')" :data-testid="`finance-shared-bookkeepers-${setup.id}`"/>
    </LabelledField>
    <LabelledField :label="t('finance.federation.viewers')">
      <RestrictionPicker v-model="viewers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.setup.accounts.nobody')" :data-testid="`finance-shared-viewers-${setup.id}`"/>
    </LabelledField>
    <FailureAlert :failure="failure"/>
    <div class="flex justify-end">
      <PrimaryButton :icon="['fas', 'floppy-disk']" :disabled="running" :data-testid="`finance-shared-save-${setup.id}`" @click="save">
        {{ t('finance.federation.save') }}
      </PrimaryButton>
    </div>
  </NeutralContainer>
</template>
