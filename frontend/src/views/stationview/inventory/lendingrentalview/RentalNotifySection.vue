/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import type {MemberOption} from '@/components/input/select/memberOption'
import RadioInput from '@/components/input/toggle/RadioInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {RentalNotify} from './rentalSettingsDraft'

/** Who hears of a guest's confirmed request: every lending manager, or the members chosen here. */
defineProps<{
  members: MemberOption[]
}>()

const notify = defineModel<RentalNotify>('notify', {required: true})
const memberIds = defineModel<string[]>('memberIds', {required: true})

const {t} = useI18n()
const ids = {managers: useId(), members: useId()}
</script>

<template>
  <NeutralContainer class="space-y-3">
    <SubHeader>{{ t('lendingRental.notifyTitle') }}</SubHeader>
    <div class="flex flex-col gap-2">
      <FieldLabel inline class="cursor-pointer" :for="ids.managers">
        <RadioInput :id="ids.managers" v-model="notify" value="managers" data-testid="rental-notify-managers"/> {{ t('lendingRental.notifyManagers') }}
      </FieldLabel>
      <FieldLabel inline class="cursor-pointer" :for="ids.members">
        <RadioInput :id="ids.members" v-model="notify" value="members" data-testid="rental-notify-members"/> {{ t('lendingRental.notifyMembers') }}
      </FieldLabel>
    </div>
    <MemberSelectInput v-if="notify === 'members'" v-model:selected="memberIds" :members="members" multiple
                       :placeholder="t('lendingRental.notifyMembersPlaceholder')" data-testid="rental-notify-picker"/>
  </NeutralContainer>
</template>
