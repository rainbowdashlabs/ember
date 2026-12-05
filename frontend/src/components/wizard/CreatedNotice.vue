/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import {useJustCreated} from './useJustCreated'

/**
 * The note on an editor a creation wizard opened for the thing it just made: everything the wizard asked
 * can be changed here. What usually comes next, such as taking stock, goes into the slot.
 */
const justCreated = useJustCreated()

const {t} = useI18n()
</script>

<template>
  <Alert v-if="justCreated" variant="success" data-testid="wizard-created-notice">
    <div class="space-y-3">
      <p>{{ t('wizard.created') }}</p>
      <slot/>
    </div>
  </Alert>
</template>
