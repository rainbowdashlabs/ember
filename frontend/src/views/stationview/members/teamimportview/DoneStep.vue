/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import Alert from '@/components/feedback/Alert.vue'

import type {TeamImportResult} from '@/api/generated/schema'

export type {TeamImportResult} from '@/api/generated/schema'

const props = defineProps<{
  result: TeamImportResult
}>()

defineEmits<{
  (e: 'start-over'): void
}>()

const { t } = useI18n()

/** What the import wrote, one count beside the other. */
const counts = computed(() => [
  {key: 'membersCreated', value: props.result.membersCreated, label: 'teamImport.membersCreated', testId: 'done-created'},
  {key: 'membersUpdated', value: props.result.membersUpdated, label: 'memberImport.membersUpdated', testId: 'done-updated'},
  {key: 'membersInvited', value: props.result.membersInvited, label: 'memberImport.membersInvited', testId: 'done-invited'},
  {key: 'rowsSkipped', value: props.result.rowsSkipped, label: 'memberImport.rowsSkipped', testId: 'done-skipped'},
  {key: 'groupsAssigned', value: props.result.groupsAssigned, label: 'memberImport.groupsAssigned', testId: undefined},
  {key: 'profileFieldsSet', value: props.result.profileFieldsSet, label: 'memberImport.fieldsSet', testId: undefined},
])
const router = useRouter()
</script>

<template>
  <SuccessContainer class="space-y-3">
    <SubHeader>{{ t('memberImport.done') }}</SubHeader>
    <div class="grid grid-cols-2 sm:grid-cols-3 gap-3 text-center">
      <div v-for="count in counts" :key="count.key" :data-testid="count.testId">
        <p class="text-xl font-bold">{{ count.value }}</p>
        <p class="text-xs text-(--text-muted)">{{ t(count.label) }}</p>
      </div>
    </div>
    <Alert v-for="w in result.warnings" :key="w" variant="info">{{ w }}</Alert>
    <ButtonRow>
      <SecondaryButton @click="$emit('start-over')">{{ t('memberImport.importAnother') }}</SecondaryButton>
      <PrimaryButton @click="router.push({ name: 'members-list' })">{{ t('memberImport.toList') }}</PrimaryButton>
    </ButtonRow>
  </SuccessContainer>
</template>
