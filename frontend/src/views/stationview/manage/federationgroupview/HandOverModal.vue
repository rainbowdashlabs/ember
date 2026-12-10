/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {GroupRole, type FederationGroupMember} from '@/api/generated/schema'

/**
 * Hands the host role to another managing station. Only a manager can take it over; a member is made a manager
 * first.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  members: FederationGroupMember[]
  busy: boolean
}>()

const emit = defineEmits<{
  handOver: [stationUid: string]
}>()

const {t} = useI18n()

const chosen = ref<string | null>(null)

const candidates = computed(() =>
    props.members.filter(member => member.role === GroupRole.MANAGER && !member.self))

watch(open, value => { if (value) chosen.value = candidates.value[0]?.stationUid ?? null })

function handOver() {
  if (chosen.value) emit('handOver', chosen.value)
}
</script>

<template>
  <Modal v-model="open" data-confirm-always>
    <form class="space-y-4" @submit.prevent="handOver">
      <SubHeader>{{ t('federationGroups.handOver') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('federationGroups.handOverHint') }}</MutedText>
      <MutedText v-if="candidates.length === 0" tag="p">{{ t('federationGroups.noOtherManager') }}</MutedText>
      <LabelledField v-else :label="t('federationGroups.newHost')">
        <SelectInput v-model="chosen" data-testid="handover-station">
          <option v-for="member in candidates" :key="member.stationUid" :value="member.stationUid">
            {{ member.stationName }}{{ member.instance ? ` (${member.instance})` : '' }}
          </option>
        </SelectInput>
      </LabelledField>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton type="submit" :disabled="busy || !chosen" data-testid="handover-submit">
          {{ t('federationGroups.handOver') }}
        </PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>
</template>
