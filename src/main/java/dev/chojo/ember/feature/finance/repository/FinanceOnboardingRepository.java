/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import jakarta.inject.Singleton;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Starting a station's finances: the grant of its first switch-on and the setup checklist.
 *
 * <p>The marker of the grant sits in {@code finance_settings}, so switching finance off and on again finds it and
 * grants nothing a second time, even when the station has taken the permission away from its Team since.
 */
@Singleton
public class FinanceOnboardingRepository {

    /**
     * Records the station's first switch-on and grants its Team type to request reimbursements, in one statement.
     * Nothing is granted when the station switched finance on before.
     *
     * @param stationId the station
     * @return {@code true} when the Team type was granted now
     */
    public boolean grantOnFirstSwitchOn(int stationId) {
        return query("""
                WITH marked AS (
                    INSERT INTO finance_settings(station_id, reimburse_granted_at)
                    VALUES (:station_id, now())
                    ON CONFLICT (station_id) DO UPDATE SET reimburse_granted_at = now()
                        WHERE finance_settings.reimburse_granted_at IS NULL
                    RETURNING station_id)
                INSERT INTO station_user_type_permission(station_id, user_type, permission_id)
                SELECT marked.station_id, :user_type, sp.id
                FROM marked
                    JOIN station_permission sp ON sp.name = :permission
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("station_id", stationId)
                        .bind("user_type", StationUserType.TEAM)
                        .bind("permission", StationPermission.FINANCE_REIMBURSE))
                .insert()
                .changed();
    }

    /**
     * Records the station's first switch-on without granting anything, for a station whose permissions are set up
     * by other means already.
     *
     * @param stationId the station
     */
    public void markGranted(int stationId) {
        query("""
                INSERT INTO finance_settings(station_id, reimburse_granted_at)
                VALUES (:station_id, now())
                ON CONFLICT (station_id) DO UPDATE SET reimburse_granted_at = coalesce(
                    finance_settings.reimburse_granted_at, now());""").single(call().bind("station_id", stationId)).insert();
    }

    /**
     * Whether the station switched finance on before and was granted then.
     *
     * @param stationId the station
     * @return {@code true} once the first switch-on is recorded
     */
    public boolean wasGranted(int stationId) {
        return query("""
                SELECT EXISTS(SELECT 1 FROM finance_settings
                              WHERE station_id = :station_id AND reimburse_granted_at IS NOT NULL) AS granted;""")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getBoolean("granted"))
                .first()
                .orElse(false);
    }

    /**
     * Whether a holder of the station has an address and the data of its tax exemption.
     *
     * @param stationId the station
     * @return {@code true} once such a holder exists
     */
    public boolean hasCompleteHolder(int stationId) {
        return query("""
                SELECT EXISTS(SELECT 1 FROM finance_holder
                              WHERE station_id = :station_id
                                AND btrim(address) <> ''
                                AND exemption_notice_date IS NOT NULL) AS complete;""")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getBoolean("complete"))
                .first()
                .orElse(false);
    }

    /**
     * Whether the station granted anybody to request reimbursements: a user type, a group or a current member.
     * Finance managers hold it through their own permission and are not counted.
     *
     * @param stationId the station
     * @return {@code true} once such a grant exists
     */
    public boolean grantsReimburse(int stationId) {
        return query("""
                SELECT EXISTS(SELECT 1 FROM station_user_type_permission sutp
                                  JOIN station_permission sp ON sp.id = sutp.permission_id
                              WHERE sutp.station_id = :station_id AND sp.name = :permission)
                    OR EXISTS(SELECT 1 FROM member_group_permission mgp
                                  JOIN member_group mg ON mg.id = mgp.group_id
                                  JOIN station_permission sp ON sp.id = mgp.permission_id
                              WHERE mg.station_id = :station_id AND sp.name = :permission)
                    OR EXISTS(SELECT 1 FROM station_member_permission smp
                                  JOIN station_member sm ON sm.id = smp.member_id
                                  JOIN station_permission sp ON sp.id = smp.permission_id
                              WHERE sm.station_id = :station_id AND sm.former = FALSE
                                AND sp.name = :permission) AS granted;""")
                .single(call().bind("station_id", stationId).bind("permission", StationPermission.FINANCE_REIMBURSE))
                .map(row -> row.getBoolean("granted"))
                .first()
                .orElse(false);
    }
}
