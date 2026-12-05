/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import ChoiceCards from '@/components/input/ChoiceCards.vue'
import type {MovementPurpose} from '@/api/generated/schema'

/**
 * What the reader wants to do, which is the one question that decides everything after it.
 *
 * <p>Only the purposes this station can start are offered. A station with nobody above it has nobody
 * to ask for anything, and offering the question anyway would end in a refusal three steps later.
 */
const props = defineProps<{
  purposes: MovementPurpose[]
}>()

const purpose = defineModel<MovementPurpose | null>({required: true})

const emit = defineEmits<{
  picked: []
}>()

const {t} = useI18n()

const options = computed(() => props.purposes.map(option => ({
  value: option,
  label: t(`movements.wizard.purpose.${option}`),
  hint: t(`movements.wizard.purpose.${option}Hint`),
  testId: `wizard-purpose-${option}`,
})))
</script>

<template>
  <div class="space-y-3">
    <SubHeader>{{ t('movements.wizard.purpose.title') }}</SubHeader>
    <ChoiceCards v-model="purpose" :options="options" @picked="emit('picked')"/>
  </div>
</template>
