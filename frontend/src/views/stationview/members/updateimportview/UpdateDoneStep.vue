/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import Alert from '@/components/feedback/Alert.vue'
import type { UpdateImportResult } from '@/api/generated/schema'

/** What an import of values wrote, and anything it points out about single rows. */
const props = defineProps<{
  result: UpdateImportResult
}>()

const emit = defineEmits<{
  startOver: []
}>()

const { t } = useI18n()
const router = useRouter()

const counts = computed(() => [
  {key: 'membersUpdated', value: props.result.membersUpdated, label: 'memberImport.membersUpdated', testId: 'done-updated'},
  {key: 'rowsSkipped', value: props.result.rowsSkipped, label: 'memberImport.rowsSkipped', testId: 'done-skipped'},
  {key: 'profileFieldsSet', value: props.result.profileFieldsSet, label: 'memberImport.fieldsSet', testId: 'done-fields'},
  {key: 'groupsAssigned', value: props.result.groupsAssigned, label: 'memberImport.groupsAssigned', testId: 'done-groups'},
])
</script>

<template>
  <SuccessContainer class="space-y-3">
    <SubHeader>{{ t('memberImport.doneTitle') }}</SubHeader>
    <div class="grid grid-cols-2 sm:grid-cols-4 gap-3 text-center">
      <div v-for="count in counts" :key="count.key" :data-testid="count.testId">
        <p class="text-xl font-bold">{{ count.value }}</p>
        <p class="text-xs text-(--text-muted)">{{ t(count.label) }}</p>
      </div>
    </div>
    <Alert v-for="warning in result.warnings" :key="warning" variant="info">{{ warning }}</Alert>
    <ButtonRow>
      <PrimaryButton :icon="['fas', 'users']" @click="router.push({ name: 'members-list' })">
        {{ t('memberImport.doneGoToList') }}
      </PrimaryButton>
      <SecondaryButton :icon="['fas', 'rotate']" @click="emit('startOver')">
        {{ t('memberImport.doneStartOver') }}
      </SecondaryButton>
    </ButtonRow>
  </SuccessContainer>
</template>
