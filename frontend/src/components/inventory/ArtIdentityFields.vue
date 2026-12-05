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
 * What an art (one kind of thing in a collection) is called, a note on it, and the icon drawn for it.
 *
 * <p>The art editor and the creation wizard both mount these fields, so an art reads the same wherever
 * it is written. Whatever a place adds between the note and the icon, such as the text partner stations
 * read, goes into the slot.
 */
const name = defineModel<string>('name', {required: true})
const note = defineModel<string>('note', {required: true})
const icon = defineModel<string | null>('icon', {required: true})
const color = defineModel<string | null>('color', {required: true})

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <FieldLabel>{{ t('inventory.art.name') }}</FieldLabel>
    <TextInput v-model="name" data-testid="art-name" :placeholder="t('inventory.art.namePlaceholder')"/>
  </div>
  <div class="space-y-1">
    <FieldLabel>{{ t('inventory.art.note') }}</FieldLabel>
    <TextInput v-model="note" data-testid="art-note" :placeholder="t('inventory.art.notePlaceholder')"/>
  </div>
  <slot/>
  <GearIconPicker v-model:icon="icon" v-model:color="color" allow-no-icon/>
</template>
