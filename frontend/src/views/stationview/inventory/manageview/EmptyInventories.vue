/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import EmptyState from '@/components/feedback/EmptyState.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'

/**
 * The stock screen of a station without any inventory, which offers the wizard first: a first inventory
 * is where the choices it explains matter most.
 */
const {t} = useI18n()
const router = useRouter()
const routes = useInventoryRoutes()
</script>

<template>
  <EmptyState>
    <div class="space-y-3">
      <p>{{ t('inventory.manage.empty') }}</p>
      <p class="text-sm">{{ t('inventory.createWizard.emptyHint') }}</p>
      <PrimaryButton
          :icon="['fas', 'wand-magic-sparkles']"
          data-testid="empty-create-inventory-wizard"
          @click="router.push({name: routes.createWizard})"
      >
        {{ t('inventory.createWizard.open') }}
      </PrimaryButton>
    </div>
  </EmptyState>
</template>
