/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.contract;

import java.util.UUID;

/**
 * A person on a partner station on whose behalf that station calls, as the serving station records them.
 *
 * @param memberUid   the person's member identity on their station
 * @param displayName the name to record them under
 */
public record FederationActor(UUID memberUid, String displayName) {}
