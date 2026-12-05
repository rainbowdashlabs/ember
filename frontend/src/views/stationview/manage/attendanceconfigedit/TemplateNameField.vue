/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import TextInput from '@/components/input/text/TextInput.vue'

/** The name of an attendance template, as the template editor and the creation wizard ask it. */
const name = defineModel<string>({required: true})

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('attendanceConfig.name') }}</FieldLabel>
    <TextInput
        :model-value="name"
        data-testid="attendance-template-name"
        :placeholder="t('attendanceConfig.namePlaceholder')"
        @update:model-value="(value: string | undefined) => (name = value ?? '')"
    />
  </div>
</template>
