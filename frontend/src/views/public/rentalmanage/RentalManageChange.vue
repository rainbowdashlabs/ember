/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import DividedList from '@/components/container/DividedList.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {getRentalTerms, RENTAL_AVAILABILITY_MAX_DAYS, rentalAvailability} from '@/api/publicRental'
import {changeGuestRental, type GuestRentalView} from '@/api/publicRentalManage'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {windowTooLong} from '@/components/lending/publicCatalogSource'
import ListAvailabilityCalendar from '@/views/stationview/inventory/lendingproductview/ListAvailabilityCalendar.vue'

/**
 * Changes a request the station has not answered yet: how many of each line, and the days, picked on the calendar
 * of the days on which all of it is free. The station hears of the change.
 */
const props = defineProps<{
  token: string
  rental: GuestRentalView
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()
const quantities = ref<Record<string, number>>(Object.fromEntries(props.rental.lines.map(line => [line.target, line.quantity])))
const dateFrom = ref(props.rental.dateFrom)
const dateTo = ref(props.rental.dateTo)

const fetchAvailability = computed(() => rentalAvailability(props.rental.stationUid))
const lines = computed(() => props.rental.lines.map(line => ({target: line.target, quantity: quantities.value[line.target] ?? line.quantity, name: line.name})))
const stationLongest = ref<number | null>(null)
useAsyncLoader(async (isCurrent) => {
  const terms = await getRentalTerms(props.rental.stationUid)
  if (isCurrent()) stationLongest.value = terms.longestDays
})
const longestDays = computed(() => Math.min(RENTAL_AVAILABILITY_MAX_DAYS, stationLongest.value ?? RENTAL_AVAILABILITY_MAX_DAYS))
const tooLong = computed(() => windowTooLong({dateFrom: dateFrom.value, dateTo: dateTo.value || null}, longestDays.value))
const changed = computed(() => dateFrom.value !== props.rental.dateFrom || (dateTo.value || dateFrom.value) !== props.rental.dateTo
  || props.rental.lines.some(line => quantities.value[line.target] !== line.quantity))

function setQuantity(target: string, quantity: number) {
  quantities.value = {...quantities.value, [target]: quantity}
}

function pick(from: string, to: string) {
  dateFrom.value = from
  dateTo.value = to
}

const {run: save, running: saving, failure} = useAsyncAction(async () => {
  await changeGuestRental(props.token, {
    dateFrom: dateFrom.value,
    dateTo: dateTo.value || null,
    lines: lines.value.map(line => ({target: line.target, quantity: line.quantity})),
  })
  emit('changed')
})
</script>

<template>
  <NeutralContainer class="space-y-4" data-testid="rental-manage-change">
    <SubHeader>{{ t('publicRentalManage.changeTitle') }}</SubHeader>
    <DividedList>
      <li v-for="line in lines" :key="line.target" class="flex flex-wrap items-center justify-between gap-3 p-3">
        <span>{{ line.name }}</span>
        <QuantityStepper :model-value="line.quantity" :label="t('lendingCart.quantityOf', {name: line.name})" :disabled="saving"
                         @update:model-value="setQuantity(line.target, $event)"/>
      </li>
    </DividedList>
    <ListAvailabilityCalendar :lines="lines" :fetch-availability="fetchAvailability" :date-from="dateFrom" :date-to="dateTo" @pick="pick"/>
    <p v-if="tooLong" class="text-sm text-error" data-testid="rental-manage-too-long">{{ t('publicRental.listTooLong', {days: longestDays}) }}</p>
    <FailureAlert :failure="failure"/>
    <ButtonRow align="end">
      <PrimaryButton :icon="['fas', 'floppy-disk']" :disabled="!changed || !dateFrom || tooLong || saving" data-testid="rental-manage-save" @click="save()">
        {{ t('publicRentalManage.save') }}
      </PrimaryButton>
    </ButtonRow>
  </NeutralContainer>
</template>
