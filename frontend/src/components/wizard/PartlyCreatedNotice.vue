/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import type {Failure} from '@/util/failure'

/**
 * What a creation wizard shows once the thing exists but a part of it could not be created: what failed,
 * and the way to the editor where the rest is added. Creating again is not offered, since the thing is
 * already there.
 */
defineProps<{
  /** What failed, with the part in its message and the server's reason kept below it. */
  failure: Failure | null
}>()

const emit = defineEmits<{
  openEditor: []
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-4" data-testid="wizard-partly-created">
    <FailureAlert :failure="failure"/>
    <PrimaryButton data-testid="wizard-open-editor" @click="emit('openEditor')">
      {{ t('wizard.openEditor') }}
    </PrimaryButton>
  </div>
</template>
