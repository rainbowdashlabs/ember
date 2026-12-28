/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import Alert from '@/components/feedback/Alert.vue'

import type {ImportResult} from '@/api/generated/schema'

export type {ImportResult} from '@/api/generated/schema'

const props = defineProps<{
  result: ImportResult
}>()

const emit = defineEmits<{
  startOver: []
  toList: []
}>()

const { t } = useI18n()

/** What the import wrote, one count beside the other. */
const counts = computed(() => [
  {key: 'membersCreated', value: props.result.membersCreated, label: 'memberImport.membersCreated', testId: 'done-created'},
  {key: 'membersUpdated', value: props.result.membersUpdated, label: 'memberImport.membersUpdated', testId: 'done-updated'},
  {key: 'membersInvited', value: props.result.membersInvited, label: 'memberImport.membersInvited', testId: 'done-invited'},
  {key: 'rowsSkipped', value: props.result.rowsSkipped, label: 'memberImport.rowsSkipped', testId: 'done-skipped'},
  {key: 'managersCreated', value: props.result.managersCreated, label: 'memberImport.managersCreated', testId: undefined},
  {key: 'managersLinked', value: props.result.managersLinked, label: 'memberImport.managersLinked', testId: undefined},
  {key: 'groupsAssigned', value: props.result.groupsAssigned, label: 'memberImport.groupsAssigned', testId: undefined},
  {key: 'profileFieldsSet', value: props.result.profileFieldsSet, label: 'memberImport.fieldsSet', testId: undefined},
])
</script>

<template>
  <SuccessContainer class="space-y-4">
    <div class="flex items-center gap-2">
      <font-awesome-icon :icon="['fas', 'check-circle']" class="text-2xl text-success" />
      <SubHeader>{{ t('memberImport.doneTitle') }}</SubHeader>
    </div>
    <div class="grid grid-cols-2 sm:grid-cols-4 gap-3 text-center">
      <div v-for="count in counts" :key="count.key" :data-testid="count.testId">
        <p class="text-xl font-bold">{{ count.value }}</p>
        <p class="text-xs text-(--text-muted)">{{ t(count.label) }}</p>
      </div>
    </div>
    <Alert v-for="warning in result.warnings" :key="warning" variant="info">{{ warning }}</Alert>
    <ButtonRow>
      <PrimaryButton :icon="['fas', 'users']" @click="emit('toList')">
        {{ t('memberImport.doneGoToList') }}
      </PrimaryButton>
      <SecondaryButton :icon="['fas', 'rotate']" @click="emit('startOver')">
        {{ t('memberImport.doneStartOver') }}
      </SecondaryButton>
    </ButtonRow>
  </SuccessContainer>
</template>
