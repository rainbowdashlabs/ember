/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import RentalManageView from './rentalmanage/RentalManageView.vue'

/** A guest's request on its own page, opened by the mailed link; the token in the address is all it needs. */
const {t} = useI18n()
const route = useRoute()
const token = computed(() => String(route.params.token ?? ''))

useHead({title: t('publicRentalManage.pageTitle'), meta: [{name: 'robots', content: 'noindex, nofollow'}]})
</script>

<template>
  <div class="mx-auto my-12 max-w-2xl px-4">
    <RentalManageView :token="token"/>
  </div>
</template>
