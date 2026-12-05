/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {MemberGroup, UserTag} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import AudienceRestrictions from '../eventshared/AudienceRestrictions.vue'

/**
 * Who may see an event group and who may sign up for it, which every appointment of the group takes over.
 * The event group editor and the creation wizard both mount these fields.
 */
const registration = defineModel<RestrictionSelection>('registration', {required: true})
const view = defineModel<RestrictionSelection>('view', {required: true})

defineProps<{
  groups: MemberGroup[]
  tags: UserTag[]
}>()

const {t} = useI18n()
</script>

<template>
  <MutedText tag="p" size="sm">{{ t('eventGroups.audienceHint') }}</MutedText>
  <AudienceRestrictions
      v-model:registration="registration" v-model:visibility="view" :groups="groups" :tags="tags"
      :registration-hint="t('eventGroups.registerAudienceHint')" :visibility-hint="t('eventGroups.viewAudienceHint')"
  />
</template>
