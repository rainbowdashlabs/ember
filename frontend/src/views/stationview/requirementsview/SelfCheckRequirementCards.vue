/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import type {SelfCheckItem} from '@/api/generated/schema'
import RequirementCard from './RequirementCard.vue'

/** The self-checks of the reader's gear still to answer, each leading to its form. */
defineProps<{
  selfChecks: readonly SelfCheckItem[]
}>()

const {t} = useI18n()
const router = useRouter()
</script>

<template>
  <RequirementCard
      v-for="selfCheck in selfChecks"
      :key="`self-check-${selfCheck.id}`"
      icon="shirt"
      :title="t('requirements.selfCheckTitle')"
      :text="t('requirements.selfCheckText')"
      :action="t('requirements.answerSelfCheck')"
      data-testid="requirement-self-check"
      @open="router.push({name: 'inventory-self-check', params: {id: selfCheck.id}})"
  />
</template>
