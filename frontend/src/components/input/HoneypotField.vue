/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'

/**
 * A form field that people never see and scripts fill in.
 *
 * <p>It is moved off the screen rather than hidden with `display: none`, which many scripts know to
 * skip, and it is kept from screen readers and from the keyboard, so nobody using the form reaches it.
 * Browsers are asked not to fill it in. The server answers a form that arrives with it filled exactly as
 * it would on success and keeps nothing.
 */
withDefaults(defineProps<{
    /** The field name a script sees; an everyday one is filled in more readily. */
    name?: string
}>(), {name: 'website'})

const value = defineModel<string>({default: ''})
const id = useId()
const {t} = useI18n()
</script>

<template>
  <div class="absolute -left-[10000px] top-auto h-px w-px overflow-hidden" aria-hidden="true">
    <label :for="id">{{ t('honeypotField.label') }}</label>
    <input
      :id="id"
      v-model="value"
      type="text"
      :name="name"
      tabindex="-1"
      autocomplete="off"
    />
  </div>
</template>
