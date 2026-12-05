/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import GearIconPicker from '@/components/input/select/GearIconPicker.vue'

/**
 * What a new inventory is called and the icon drawn for it. The create dialog and the creation wizard both
 * mount these fields, so a new inventory is named the same way in both.
 */
const name = defineModel<string>('name', {required: true})
const icon = defineModel<string | null>('icon')
const color = defineModel<string | null>('color')

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('inventory.manage.name') }}</FieldLabel>
    <TextInput v-model="name" data-testid="inventory-name" :placeholder="t('inventory.manage.namePlaceholder')"/>
  </div>
  <slot/>
  <GearIconPicker v-model:color="color" v-model:icon="icon" allow-no-icon/>
</template>
