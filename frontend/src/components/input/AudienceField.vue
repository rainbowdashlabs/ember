/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import LabelledField from '@/components/input/LabelledField.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import type {RestrictionSelection} from '@/api/types'
import type {AudienceChoices} from './audienceChoices'

/**
 * A labelled audience of people picked by member type, group, tag or one by one, for whoever runs or looks
 * after something: the owners of a budget, the managers of an event category.
 */
const audience = defineModel<RestrictionSelection>({required: true})

defineProps<{
  choices: AudienceChoices
  label: string
  help: string
  /** What the picker shows while nobody is named. */
  emptyText: string
  testId: string
}>()
</script>

<template>
  <LabelledField :label="label" :help="help">
    <RestrictionPicker v-model="audience" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                       show-members :empty-text="emptyText" :data-testid="testId"/>
  </LabelledField>
</template>
