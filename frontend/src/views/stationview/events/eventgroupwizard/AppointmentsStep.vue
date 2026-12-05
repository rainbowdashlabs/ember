/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import EventGroupNewPartFields from '../eventgroupeditview/EventGroupNewPartFields.vue'
import type {SetRow} from '../eventgroupeditview/eventGroupSetRow'
import {blankPart, type DraftPart} from './eventGroupWizard'

/**
 * The appointments of the new event group, written with the parts editor's own fields, each put into one of
 * the blocks and marked as required where every sign-up has to hold it. They are created after the group.
 */
const parts = defineModel<DraftPart[]>({required: true})

const props = defineProps<{
  sets: SetRow[]
}>()

const {t} = useI18n()

const setOptions = computed(() => props.sets.map((set, index) => ({value: index, name: set.name})))

function update(index: number, changed: Partial<DraftPart>) {
  parts.value = parts.value.map((part, i) => (i === index ? {...part, ...changed} : part))
}

function add() {
  parts.value = [...parts.value, blankPart()]
}

function remove(index: number) {
  parts.value = parts.value.filter((_, i) => i !== index)
}
</script>

<template>
  <div class="space-y-4">
    <MutedText v-if="parts.length === 0" tag="p" size="sm">{{ t('eventGroupWizard.noAppointments') }}</MutedText>
    <NeutralContainer v-for="(part, index) in parts" :key="part.key" class="space-y-3" :data-testid="`event-group-wizard-part-${index}`">
      <EventGroupNewPartFields
          :model-value="part"
          :set="part.setIndex"
          :sets="setOptions"
          @update:model-value="value => update(index, value)"
          @update:set="setIndex => update(index, {setIndex})"
      />
      <div class="flex items-center justify-between gap-3">
        <FieldLabel inline>
          <ToggleInput :model-value="part.required" @update:model-value="required => update(index, {required})"/>
          {{ t('eventGroups.required') }}
        </FieldLabel>
        <DeleteButton :label="t('eventGroupWizard.removeAppointment')" @click="remove(index)"/>
      </div>
    </NeutralContainer>
    <SecondaryButton :icon="['fas', 'plus']" data-testid="event-group-wizard-add-part" @click="add">
      {{ t('eventGroupWizard.addAppointment') }}
    </SecondaryButton>
  </div>
</template>
