/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import TimeRulesEditor from '@/components/attendance/timerules/TimeRulesEditor.vue'
import type {TimeRuleDraft} from '@/components/attendance/timerules/timeRuleDraft'
import type {TimeRuleChoices} from '@/components/attendance/timerules/timeRuleChoices'

/**
 * A template's preparation and follow-up rules with the hint that sheets copy them. The template editor's
 * card and the creation wizard both mount this; each saves the rules its own way.
 */
const rules = defineModel<TimeRuleDraft[]>({required: true})

defineProps<{
  choices: TimeRuleChoices
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-3">
    <MutedText tag="p" size="sm">{{ t('attendanceTimeRules.templateHint') }}</MutedText>
    <TimeRulesEditor v-model="rules" :groups="choices.groups" :members="choices.members" :tags="choices.tags"/>
  </div>
</template>
