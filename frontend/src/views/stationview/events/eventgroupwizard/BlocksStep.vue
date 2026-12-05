/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import EventGroupSetsSection from '../eventgroupeditview/EventGroupSetsSection.vue'
import type {SetRow} from '../eventgroupeditview/eventGroupSetRow'

/**
 * The blocks of the new event group, with the editor's own blocks section and examples of what minimum and
 * maximum make of a block. Nothing is created yet, so no block holds appointments.
 */
const sets = defineModel<SetRow[]>({required: true})

const {t} = useI18n()
</script>

<template>
  <div class="space-y-3">
    <MutedText tag="p" size="sm">{{ t('eventGroupWizard.blocksExamples') }}</MutedText>
    <EventGroupSetsSection v-model="sets" :part-counts="{}" :stored-minimums="{}"/>
  </div>
</template>
