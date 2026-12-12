/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {computed} from 'vue'
import {useRoute} from 'vue-router'
import {socialMeta} from '~/util/socialMeta'
import RentalManageView from '~/views/public/rentalmanage/RentalManageView.vue'

definePageMeta({
  layout: 'embed',
  name: 'embed-station-rental-manage',
})

const {t} = useI18n()
const route = useRoute()
const token = computed(() => String(route.params.token ?? ''))

useHead({
  title: t('pageHead.embedRentalManage.title'),
  meta: socialMeta({
    title: t('pageHead.embedRentalManage.title'),
    description: t('pageHead.embedRentalManage.description'),
  }),
})
</script>

<template>
  <div class="p-4 sm:p-6" data-testid="embed-rental-manage">
    <RentalManageView :token="token"/>
  </div>
</template>
