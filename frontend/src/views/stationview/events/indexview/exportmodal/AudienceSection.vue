/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {namesSomebody} from '@/components/input/restriction'
import type {RestrictionSelection} from '@/api/types'
import type {MemberGroup, UserTag} from '@/api/generated/schema'

/**
 * Whom the exported appointments are meant for. An appointment is listed where its sign-up names one of
 * the entries chosen here, and, once something is chosen, those for everybody can be left out.
 */
const audience = defineModel<RestrictionSelection>('audience', {required: true})
const openToAll = defineModel<boolean>('openToAll', {required: true})

defineProps<{
  groups: MemberGroup[]
  tags: UserTag[]
}>()

const {t} = useI18n()

const narrowed = computed(() => namesSomebody(audience.value))
</script>

<template>
  <div class="space-y-2" data-testid="export-audience">
    <FieldLabel>{{ t('events.exportAudience') }}</FieldLabel>
    <RestrictionPicker
        v-model="audience"
        :groups="groups"
        :tags="tags"
        :show-mode="false"
        :empty-text="t('events.exportAudienceAll')"
    />
    <template v-if="narrowed">
      <MutedText tag="p" size="sm">{{ t('events.exportAudienceHint') }}</MutedText>
      <ToggleSetting
          v-model="openToAll"
          :label="t('events.exportOpenToAll')"
          :hint="t('events.exportOpenToAllHint')"
      />
    </template>
  </div>
</template>
