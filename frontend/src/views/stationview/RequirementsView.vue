/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { ref, computed, onMounted } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import RequirementCard from './requirementsview/RequirementCard.vue'
import SignatureRequirementCards from './requirementsview/SignatureRequirementCards.vue'
import PaymentRequirementCards from './requirementsview/PaymentRequirementCards.vue'
import SelfCheckRequirementCards from './requirementsview/SelfCheckRequirementCards.vue'
import {listOwnDues} from '@/api/finance'
import {DuesStatus, StationModule, type FinanceOwnDues, type RegistrationUpdateItem, type RequirementsResponse} from '@/api/generated/schema'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {getRequirements} from '@/api/requirements'
import {usableRedirect} from '@/util/redirect'
import {formatDate, stationToday} from '@/util/format'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const loading = ref(true)
const data = ref<RequirementsResponse | null>(null)

/**
 * What holds the reader here until it is dealt with.
 *
 * <p>A self-check is deliberately not one of them, and neither is a registration short of an
 * answer or a document waiting for a signature. They are offered below with everything else, and a
 * task due in four weeks must not meet a member with a wall every time they sign in.
 */
const blocking = computed(() =>
    data.value != null && (data.value.profileIncomplete || data.value.forcedForms.length > 0 || data.value.forcedQuizzes.length > 0)
)

const selfChecks = computed(() => data.value?.selfChecks ?? [])

/** Registrations owing an answer to a question their appointment gained after the sign-up. */
const registrationUpdates = computed(() => data.value?.registrationUpdates ?? [])

/** Documents waiting for the reader's signature, or for one they give for somebody in their care. */
const pendingSignatures = computed(() => data.value?.pendingSignatures ?? [])

const {isModuleEnabled} = usePermissions()
const {stationTimezone} = useSession()

/**
 * The open payments of the reader and those they look after that are asked already and not reported as paid. They
 * are offered with the rest and never hold anybody here.
 */
const payments = ref<FinanceOwnDues[]>([])

/** Reads the open payments, none where the station keeps no finances or they cannot be read. */
async function loadPayments() {
  if (!isModuleEnabled(StationModule.FINANCE)) return
  const today = stationToday(stationTimezone.value)
  const own = await listOwnDues().catch(() => [])
  payments.value = own.filter(item => item.entry.status === DuesStatus.OPEN && item.entry.reportedPaidAt === null
      && (item.entry.requestedFrom === null || item.entry.requestedFrom <= today))
}

const hasAnything = computed(() => blocking.value || selfChecks.value.length > 0 || registrationUpdates.value.length > 0
    || pendingSignatures.value.length > 0 || payments.value.length > 0)

/** Whether the reader was sent here on their way somewhere else rather than coming here themselves. */
const sentHere = computed(() => typeof route.query.redirect === 'string')

/** Names whose registration it is only where it is not the reader's own. */
function registrationText(update: RegistrationUpdateItem): string {
    const date = formatDate(update.eventDate)
    return update.memberName
        ? t('requirements.registrationTextFor', {date, name: update.memberName})
        : t('requirements.registrationText', {date})
}

function redirectAway() {
    const redirect = route.query.redirect
    const target = typeof redirect === 'string' ? redirect : null
    router.replace(usableRedirect(target) ? target : '/station/dashboard/overview')
}

onMounted(async () => {
    try {
        const [requirements] = await Promise.all([getRequirements(), loadPayments()])
        data.value = requirements
    } catch {
        redirectAway()
        return
    }
    loading.value = false
    if (!blocking.value && (sentHere.value || !hasAnything.value)) {
        redirectAway()
    }
})
</script>

<template>
    <ViewContent
        :title="t('pages.station-requirements.title')"
        :subtitle="t('pages.station-requirements.subtitle')"
    >
        <Spinner v-if="loading" />
        <template v-else-if="hasAnything">
            <div class="space-y-4 max-w-xl">
                <RequirementCard
                    v-if="data!.profileIncomplete"
                    icon="user"
                    :title="t('requirements.profileTitle')"
                    :text="t('requirements.profileText')"
                    :action="t('requirements.fillOut')"
                    @open="router.push('/station/profile')"
                />
                <RequirementCard
                    v-for="form in data!.forcedForms"
                    :key="`form-${form.id}`"
                    icon="square-poll-vertical"
                    :title="form.title"
                    :text="t('requirements.formText')"
                    :action="t('requirements.fillOut')"
                    @open="router.push(`/station/forms/${form.id}/fill`)"
                />
                <RequirementCard
                    v-for="quiz in data!.forcedQuizzes"
                    :key="`quiz-${quiz.id}`"
                    icon="graduation-cap"
                    :title="quiz.title"
                    :text="t('requirements.quizText')"
                    :action="t('requirements.startQuiz')"
                    @open="router.push({name: 'quiz-test-take', params: {id: quiz.id}})"
                />
                <RequirementCard
                    v-for="update in registrationUpdates"
                    :key="`registration-${update.registrationId}`"
                    icon="calendar-days"
                    :title="update.eventName"
                    :text="registrationText(update)"
                    :action="t('requirements.updateRegistration')"
                    data-testid="requirement-registration-update"
                    @open="router.push({name: 'event-detail-date', params: {id: update.eventId, date: update.eventDate}})"
                />
                <SignatureRequirementCards :signatures="pendingSignatures"/>
                <PaymentRequirementCards :payments="payments" :on-reported="loadPayments"/>
                <SelfCheckRequirementCards :self-checks="selfChecks"/>
            </div>
        </template>
    </ViewContent>
</template>
