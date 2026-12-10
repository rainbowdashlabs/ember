/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {socialMeta} from '~/util/socialMeta'

// TODO mount the guest's manage view here once it exists.
definePageMeta({
  layout: 'embed',
  name: 'embed-station-rental-manage',
})

const {t} = useI18n()

useHead({
  title: t('pageHead.embedRentalManage.title'),
  meta: socialMeta({
    title: t('pageHead.embedRentalManage.title'),
    description: t('pageHead.embedRentalManage.description'),
  }),
})
</script>

<template>
  <div data-testid="embed-rental-manage"/>
</template>
