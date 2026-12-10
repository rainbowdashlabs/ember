/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {FinanceDuesPlan} from '@/api/generated/schema'
import {listEventFees, type EventBudgetOwner} from '@/api/finance'
import type {DuesPlanDraft} from '@/components/finance/dues'
import {formatCents} from '@/components/finance/money'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import DuesPlanDialog from '../../finance/duesview/DuesPlanDialog.vue'
import {useEventFeeSetup, type EventFeeSetup} from './useEventFeeSetup'
import type {EventFeeDate} from './feeDates'
import EventFeeSectionRow from './EventFeeSectionRow.vue'

/**
 * The fee of an appointment or event group as its editor sets it, for whoever edits it and keeps the books of an
 * account. Once saved, the fees asked on its date are listed with how many paid, each changed here, and a further one
 * asked; whoever is signed up for the date pays. Not saved yet, the fee is only drafted and held in `pending`, which
 * the editor asks once the appointment exists. A series asks its fee per date on the date's page, so for one the
 * section only points there.
 *
 * <p>An event group has one fee, which hangs on its first part and follows the group's sign-ups. The fees already
 * asked on its other parts, or on the appointment a new group starts from, are listed too with the part they hang on,
 * and while any fee exists none is asked or drafted besides it, so no member owes twice.
 */
const props = defineProps<{
  /** The appointment the fee hangs on, the first part of an event group, nothing while it is not saved. */
  eventId: number | null
  /** The date of it the fee is asked on, nothing while the editor has none. */
  date: string | null
  eventName: string
  /** The appointment or event group whose budget a new fee starts from, nothing while it is not saved. */
  owner: EventBudgetOwner | null
  /** Whether it is an event group, which shows that its sign-ups pay once and asks one fee at most. */
  group?: boolean
  /** Whether it is a series, whose fee is asked per date on the date's page, which the section then only points to. */
  series?: boolean
  /** Further appointment dates whose fees count as the group's, such as its other parts, each named by its part. */
  others?: readonly EventFeeDate[]
  /** What asking a fee needs, where the page already loaded it; left out, the section loads its own. */
  setup?: EventFeeSetup
  /** Whether the section sits inside a titled section of a form, which then draws neither a box nor a heading. */
  embedded?: boolean
}>()

const pending = defineModel<DuesPlanDraft | null>('pending', {default: null})

const {t} = useI18n()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const plans = ref<FinanceDuesPlan[]>([])
const otherPlans = ref<{plan: FinanceDuesPlan; part: string}[]>([])
const open = ref(false)
const editing = ref<FinanceDuesPlan | null>(null)
const editingPending = ref(false)

const saved = computed(() => !props.series && props.eventId !== null && props.date !== null)
const setup = props.setup ?? useEventFeeSetup(() => props.owner, () => true)
const {reach, bookkeeping, partners, mayAsk, categories, choices, defaults} = setup
const event = computed(() => ({eventId: props.eventId ?? 0, date: props.date ?? today.value, name: props.eventName}))
const anyFee = computed(() => plans.value.length > 0 || otherPlans.value.length > 0)

const {failure, reload} = useAsyncLoader(async () => {
  const others = props.series ? [] : props.others ?? []
  const [loaded, ofOthers] = await Promise.all([
    saved.value ? listEventFees(props.eventId!, props.date!) : Promise.resolve([]),
    Promise.all(others.map(async other => (await listEventFees(other.eventId, other.date)).map(plan => ({plan, part: other.name})))),
    props.setup ? Promise.resolve() : setup.load(),
  ])
  plans.value = loaded
  otherPlans.value = ofOthers.flat()
})

/** Whether a further fee may be asked: never besides an event group's fee, nor while the fees could not be read. */
const mayAskMore = computed(() => mayAsk.value && failure.value === null && !(props.group && anyFee.value))

watch(() => JSON.stringify([props.eventId, props.date, props.others ?? []]), () => void reload())

/** Opens the dialog on a new fee, a stored one, or the drafted one. */
function ask(plan: FinanceDuesPlan | null, draft = false) {
  editing.value = plan
  editingPending.value = draft
  open.value = true
}

function collect(draft: DuesPlanDraft) {
  pending.value = draft
}
</script>

<template>
  <component :is="embedded ? 'div' : NeutralContainer" v-if="mayAsk || anyFee" class="space-y-3" data-testid="event-fee-section">
    <SubHeader v-if="!embedded">{{ t('finance.dues.event.title') }}</SubHeader>
    <FailureAlert :failure="failure"/>
    <MutedText v-if="series" tag="p" size="sm" data-testid="event-fee-section-series">{{ t('finance.dues.event.seriesHint') }}</MutedText>
    <template v-else>
      <MutedText tag="p" size="sm">{{ group ? t('finance.dues.event.groupHint') : t('finance.dues.event.hint') }}</MutedText>
      <ul v-if="anyFee" class="divide-y divide-(--border)">
        <EventFeeSectionRow v-for="plan in plans" :key="plan.id" :plan="plan" :editable="mayAsk" @edit="ask(plan)"/>
        <EventFeeSectionRow v-for="other in otherPlans" :key="other.plan.id" :plan="other.plan" :part="other.part" :editable="mayAsk"
                            @edit="ask(other.plan)"/>
      </ul>
      <div v-if="!saved && pending" class="flex flex-wrap items-center justify-between gap-2" data-testid="event-fee-section-pending">
        <span>
          <span class="font-medium">{{ pending.name }}</span>
          <MutedText tag="span" size="sm" class="ml-2">{{ group ? t('finance.dues.event.pendingGroup') : t('finance.dues.event.pending') }}</MutedText>
        </span>
        <span class="flex items-center gap-2">
          <span class="font-mono">{{ formatCents(pending.amountCents ?? 0) }}</span>
          <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" data-testid="event-fee-section-pending-edit" @click="ask(null, true)"/>
          <DeleteButton data-testid="event-fee-section-pending-remove" @click="pending = null"/>
        </span>
      </div>
      <SecondaryButton v-if="mayAskMore && (saved || !pending)" :icon="['fas', 'plus']" data-testid="event-fee-section-ask" @click="ask(null)">
        {{ t('finance.dues.event.ask') }}
      </SecondaryButton>
    </template>
    <DuesPlanDialog v-if="mayAsk && !series" v-model="open" :reach="reach" :plan="editing" :accounts="bookkeeping" :partners="partners"
                    :categories="categories" :choices="choices" :today="today" :event="event" :defaults="defaults"
                    :collect="saved || editing ? undefined : collect" :pending="editingPending ? pending : null" :on-saved="reload"/>
  </component>
</template>
