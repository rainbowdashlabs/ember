/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import SearchInput from '@/components/input/text/SearchInput.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import type {CatalogSort} from './useCatalogQuery'

/**
 * How the catalog is narrowed: the days gear is wanted, a search, one lending station or only those the
 * cart already asks, and the order. The two filters by station show only where the catalog holds several.
 */
const search = defineModel<string>('search', {required: true})
const dateFrom = defineModel<string>('dateFrom', {required: true})
const dateTo = defineModel<string>('dateTo', {required: true})
const station = defineModel<string>('station', {required: true})
const sort = defineModel<CatalogSort>('sort', {required: true})
const onlyInCart = defineModel<boolean>('onlyInCart', {required: true})

defineProps<{
  stations: {id: string; name: string}[]
  /** Whether the catalog holds the gear of several stations. */
  showsStations: boolean
}>()

const {t} = useI18n()
const fromId = useId()
const toId = useId()
const searchId = useId()
const stationId = useId()
const sortId = useId()
const inCartId = useId()
</script>

<template>
  <div class="space-y-3">
    <div class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
      <div class="space-y-1">
        <FieldLabel :for="fromId">{{ t('lending.dateFrom') }}</FieldLabel>
        <DateInput :id="fromId" v-model="dateFrom" data-testid="lending-catalog-from"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="toId">{{ t('lending.dateTo') }}</FieldLabel>
        <DateInput :id="toId" v-model="dateTo" :min="dateFrom || undefined" data-testid="lending-catalog-to"/>
      </div>
      <div class="space-y-1 sm:col-span-2">
        <FieldLabel :id="searchId">{{ t('lendingCatalog.search') }}</FieldLabel>
        <SearchInput v-model="search" :aria-labelledby="searchId" :placeholder="t('lendingCatalog.searchPlaceholder')"
                     data-testid="lending-catalog-search"/>
      </div>
    </div>
    <div class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
      <div v-if="showsStations" class="space-y-1">
        <FieldLabel :for="stationId">{{ t('lendingCatalog.station') }}</FieldLabel>
        <SelectInput :id="stationId" v-model="station" class="w-full" data-testid="lending-catalog-station">
          <option value="">{{ t('lendingCatalog.allStations') }}</option>
          <option v-for="option in stations" :key="option.id" :value="option.id">{{ option.name }}</option>
        </SelectInput>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="sortId">{{ t('lendingCatalog.sort') }}</FieldLabel>
        <SelectInput :id="sortId" v-model="sort" class="w-full" data-testid="lending-catalog-sort">
          <option value="best">{{ search.trim() ? t('lendingCatalog.sortBest') : t('lendingCatalog.sortNearest') }}</option>
          <option value="name">{{ t('lendingCatalog.sortName') }}</option>
        </SelectInput>
      </div>
      <div v-if="showsStations" class="flex items-center gap-2 sm:col-span-2 sm:self-end sm:pb-2">
        <CheckboxInput :id="inCartId" v-model="onlyInCart" data-testid="lending-catalog-in-cart"/>
        <FieldLabel :for="inCartId">{{ t('lendingCatalog.onlyInCart') }}</FieldLabel>
      </div>
    </div>
  </div>
</template>
