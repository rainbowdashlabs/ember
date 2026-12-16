/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { ref } from 'vue'
import { session } from '@/api'
import {
  acceptStorage, denyStorage, getConsent, getGrantedScopes,
  getStoredLegalVersions, type StorageConsent, type StorageNecessityName,
} from '@/api/storage'
import { useConsentGuard } from '@/composables/useConsentGuard'

/**
 * Whether a version stored in the browser still stands for the document in force: the current
 * version, or the legacy hash the server still takes as it.
 */
function covers(stored: string | null | undefined, version: string, legacyVersion: string): boolean {
  return stored === version || stored === legacyVersion
}

/**
 * The storage-consent gate on the login page and the legal documents behind it.
 *
 * Consent is stored in the browser together with the document versions it was given for, so a
 * new version of any of the three documents withdraws the stored consent and the gate is shown
 * again. After a successful login the same versions are recorded against the account.
 */
export function useLoginConsent() {
  const {setNeedsReconsent} = useConsentGuard()
  const consent = ref<StorageConsent | null>(getConsent())
  /** Starts with no optional group allowed, so allowing one is a choice the visitor makes, never a default. */
  const scopes = ref<StorageNecessityName[]>(consent.value === 'accepted' ? getGrantedScopes() : [])
  const consentHtml = ref('')
  const consentLoading = ref(false)

  const consentVersion = ref('')
  const privacyVersion = ref('')
  const tosVersion = ref('')
  let answeredHere = false

  const showPrivacyPolicy = ref(false)
  const privacyPolicyHtml = ref('')
  const privacyPolicyLoading = ref(false)

  const showTos = ref(false)
  const tosHtml = ref('')
  const tosLoading = ref(false)

  async function loadConsentText() {
    consentLoading.value = true
    try {
      const [consentData, versions] = await Promise.all([
        session.getConsentText(),
        session.getLegalVersions(),
      ])
      consentHtml.value = consentData.html
      consentVersion.value = versions.consentVersion
      privacyVersion.value = versions.privacyVersion
      tosVersion.value = versions.tosVersion

      const stored = getStoredLegalVersions()
      const outdated = !covers(stored.consent, versions.consentVersion, versions.legacyConsentVersion)
        || !covers(stored.privacy, versions.privacyVersion, versions.legacyPrivacyVersion)
        || !covers(stored.tos, versions.tosVersion, versions.legacyTosVersion)
      if (consent.value === 'accepted' && stored.consent && outdated) {
        consent.value = null
      }
    } catch {
      consentHtml.value = ''
    }
    consentLoading.value = false
  }

  /**
   * Opens a legal document, fetching it the first time it is asked for.
   */
  async function openDocument(
    shown: typeof showTos,
    html: typeof tosHtml,
    loading: typeof tosLoading,
    fetch: () => Promise<{html: string}>,
  ) {
    shown.value = true
    if (html.value) return
    loading.value = true
    try {
      html.value = (await fetch()).html
    } catch {
      html.value = ''
    }
    loading.value = false
  }

  function loadPrivacyPolicy() {
    return openDocument(showPrivacyPolicy, privacyPolicyHtml, privacyPolicyLoading,
      () => session.getPrivacyPolicy())
  }

  function loadTos() {
    return openDocument(showTos, tosHtml, tosLoading, () => session.getTermsOfService())
  }

  function acceptCurrentVersions() {
    acceptStorage({
      consent: consentVersion.value,
      privacy: privacyVersion.value,
      tos: tosVersion.value,
    }, scopes.value)
    consent.value = 'accepted'
    answeredHere = true
  }

  function deny() {
    denyStorage()
    consent.value = 'denied'
  }

  /**
   * Asks again after a refusal. The stored refusal stays until the gate is answered, so leaving the
   * page in between keeps it as it was; accepting replaces it.
   */
  function reconsider() {
    consent.value = null
  }

  /**
   * Whether the current versions were agreed to in this browser before signing in: on this page, or earlier,
   * as the stored consent shows. That agreement was given by whoever signs in now, so asking again straight
   * after signing in would only repeat the question.
   */
  function agreedOnThisDevice(status: {
    currentConsentVersion: string
    currentPrivacyVersion: string
    currentTosVersion: string
  }): boolean {
    const onThisPage = answeredHere && consentVersion.value === status.currentConsentVersion
      && privacyVersion.value === status.currentPrivacyVersion && tosVersion.value === status.currentTosVersion
    if (onThisPage) return true
    const stored = getStoredLegalVersions()
    return getConsent() === 'accepted' && stored.consent === status.currentConsentVersion
      && stored.privacy === status.currentPrivacyVersion && stored.tos === status.currentTosVersion
  }

  /**
   * Records consent against the account after login. An account that consented to older versions
   * is flagged for re-consent rather than silently updated, unless the current versions were agreed
   * to in this browser before signing in (see {@link agreedOnThisDevice}).
   */
  async function recordAfterLogin() {
    try {
      const status = await session.getConsentStatus()
      const current = {
        consent: status.currentConsentVersion,
        privacy: status.currentPrivacyVersion,
        tos: status.currentTosVersion,
      }
      if (!status.consented || (!status.current && agreedOnThisDevice(status))) {
        await session.recordConsent({
          consentVersion: consentVersion.value || status.currentConsentVersion,
          privacyVersion: privacyVersion.value || status.currentPrivacyVersion,
          tosVersion: tosVersion.value || status.currentTosVersion,
        })
        acceptStorage(current)
        return
      }
      if (!status.current) {
        setNeedsReconsent(true)
        return
      }
      acceptStorage(current)
    } catch {
      return
    }
  }

  return {
    consent,
    scopes,
    consentHtml,
    consentLoading,
    showPrivacyPolicy,
    privacyPolicyHtml,
    privacyPolicyLoading,
    showTos,
    tosHtml,
    tosLoading,
    loadConsentText,
    loadPrivacyPolicy,
    loadTos,
    acceptCurrentVersions,
    deny,
    reconsider,
    recordAfterLogin,
  }
}

/** The consent a way in asks, as {@link useLoginConsent} hands it over. */
export type LoginConsent = ReturnType<typeof useLoginConsent>
