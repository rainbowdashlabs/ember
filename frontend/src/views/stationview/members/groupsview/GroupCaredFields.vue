/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import {memberGroups, profileFields} from '@/api'
import {useSession} from '@/composables/useSession'
import {FieldCareAccess, StationPermission, type FieldCare, type ProfileField} from '@/api/generated/schema'

/**
 * The profile fields this group looks after, as a summary. Which groups look after a field is set on the field
 * itself, so each entry leads there for whoever configures the fields.
 */
const props = defineProps<{
  groupId: number
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const cared = ref<FieldCare[]>([])
const fields = ref<ProfileField[]>([])
const configures = hasPermission(StationPermission.MEMBER_FIELDS)

let asked = 0

watch(() => props.groupId, async (groupId) => {
  const request = ++asked
  const [found, all] = await Promise.all([
    memberGroups.getCaredFields(groupId).catch(() => [] as FieldCare[]),
    fields.value.length > 0 ? Promise.resolve(fields.value) : profileFields.listFields().catch(() => []),
  ])
  if (request !== asked) return
  cared.value = found
  fields.value = all
}, {immediate: true})

const rows = computed(() => cared.value.map(entry => ({
  fieldId: entry.fieldId,
  name: fields.value.find(field => field.id === entry.fieldId)?.name ?? `#${entry.fieldId}`,
  writes: entry.access === FieldCareAccess.EDIT,
})).sort((a, b) => a.name.localeCompare(b.name)))
</script>

<template>
  <section class="space-y-2 pt-4" data-testid="group-cared-fields">
    <SubHeader>{{ t('membersConfig.caretakers.groupTitle') }}</SubHeader>
    <MutedText tag="p" size="sm">{{ t('membersConfig.caretakers.groupHint') }}</MutedText>
    <MutedText v-if="rows.length === 0" tag="p" size="sm">{{ t('membersConfig.caretakers.groupNone') }}</MutedText>
    <ul v-else class="space-y-1">
      <li v-for="row in rows" :key="row.fieldId" class="flex items-center gap-2">
        <RouterLink v-if="configures" to="/station/members/config" class="min-w-0 truncate">{{ row.name }}</RouterLink>
        <span v-else class="min-w-0 truncate">{{ row.name }}</span>
        <SecondaryBadge>{{ row.writes ? t('membersConfig.caretakers.edit') : t('membersConfig.caretakers.read') }}</SecondaryBadge>
      </li>
    </ul>
  </section>
</template>
