/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'

/** The name of an appointment, as the appointment form and the creation wizard ask it. */
const name = defineModel<string>({required: true})

const {t} = useI18n()
</script>

<template>
  <TextInput v-model="name" :aria-label="t('events.name')" :placeholder="t('events.namePlaceholder')"
             class="text-lg font-semibold" data-testid="event-name"/>
</template>
