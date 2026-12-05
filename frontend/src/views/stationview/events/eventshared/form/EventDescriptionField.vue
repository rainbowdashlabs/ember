/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MarkdownEditor from '@/components/input/MarkdownEditor.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'

/** What an appointment is about, as the appointment form and the creation wizard ask it. */
const description = defineModel<string>({required: true})

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('events.description') }}</FieldLabel>
    <MarkdownEditor v-model="description" :placeholder="t('events.descriptionPlaceholder')"/>
  </div>
</template>
