/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import type {PublicSectionResponse} from '@/api/generated/schema'
import {PUBLIC_SECTION_ICONS, publicSectionName} from '@/util/publicSections'

/**
 * A built-in page of the public site in the page list. It cannot be edited; it can be renamed by page managers and
 * shown or hidden by whoever holds the permission of its switch.
 */
const props = defineProps<{
  entry: PublicSectionResponse
  canManage: boolean
}>()

const emit = defineEmits<{
  rename: [entry: PublicSectionResponse]
  'set-shown': [entry: PublicSectionResponse, shown: boolean]
}>()

const {t} = useI18n()

const name = computed(() => publicSectionName(props.entry.section, props.entry.title, t))
</script>

<template>
  <NeutralContainer
      :data-testid="`public-section-row-${props.entry.section}`"
      class="flex items-center gap-3 my-1"
  >
    <font-awesome-icon :icon="PUBLIC_SECTION_ICONS[props.entry.section]" class="h-4 w-4 text-(--text-muted)" :title="t('stationPages.sections.builtIn')"/>
    <div class="flex-1 min-w-0 flex items-center gap-2 flex-wrap">
      <span class="font-medium truncate" :class="{'text-(--text-muted)': !props.entry.shown}">{{ name }}</span>
      <SuccessBadge v-if="props.entry.shown">{{ t('stationPages.published') }}</SuccessBadge>
      <SecondaryBadge v-else>{{ t('stationPages.sections.hidden') }}</SecondaryBadge>
    </div>

    <div class="flex items-center gap-1 shrink-0">
      <IconButton
          v-if="props.entry.canSwitch"
          :icon="['fas', props.entry.shown ? 'eye' : 'eye-slash']"
          :label="props.entry.shown ? t('stationPages.sections.hide') : t('stationPages.sections.show')"
          :data-testid="`public-section-shown-${props.entry.section}`"
          @click="emit('set-shown', props.entry, !props.entry.shown)"
      />
      <ActionsMenu v-if="props.canManage" :label="t('stationPages.menu')" :test-id="`public-section-menu-${props.entry.section}`">
        <DropdownMenuItem :icon="['fas', 'pen']" @click="emit('rename', props.entry)">
          {{ t('stationPages.sections.rename') }}
        </DropdownMenuItem>
      </ActionsMenu>
    </div>
  </NeutralContainer>
</template>
