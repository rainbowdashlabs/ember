/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

/**
 * One step of the demo data seed run. Implementations are collected through a Guice multibinding
 * and executed by {@link DemoService} in ascending {@link #order()}; steps sharing an order value
 * run in parallel, so a step may only depend on data produced by a strictly lower order.
 *
 * <p>The order constants name the bands the seed run walks. Foreign-key dependencies are expressed
 * by picking a higher band, never by relying on the iteration order of the injected set.
 */
public interface DemoSeeder {
    /**
     * The plaintext password every seeded demo account shares.
     */
    String PASSWORD = "demo";

    /**
     * The station and its administrator account.
     */
    int STATION = 0;

    /**
     * Members, groups, tags and profile data every other step builds on.
     */
    int MEMBERS = 10;

    /**
     * The mirrored second station federated with the primary one.
     */
    int MIRROR_STATION = 20;

    /**
     * Events and event templates.
     */
    int EVENTS = 30;

    /**
     * News articles.
     */
    int NEWS = 40;

    /**
     * Lost and found items.
     */
    int LOST_AND_FOUND = 50;

    /**
     * The last band that changes who is a member of a station.
     *
     * <p>A waiting list ends in people joining and people withdrawing, and somebody who withdrew
     * after being invited leaves no member behind. That deletion cannot happen beside a seeder
     * reading the roster: the reader lists the member, the deletion lands, and the write that
     * follows points at somebody who is no longer there. Everything from here on reads a roster
     * that has stopped moving.
     */
    int WAITING_LIST = 15;

    /**
     * Independent feature modules; everything in this band runs in parallel.
     */
    int MODULES = 60;

    /**
     * Modules that consume the federation partner created in {@link #MODULES}.
     */
    int FEDERATED_MODULES = 70;

    /**
     * The federation group, once every station it joins and every pair it takes over exists. A band of its
     * own, because joining rewrites pairs that the federated modules read and write in parallel.
     */
    int FEDERATION_GROUP = 75;

    /**
     * The notification showcase, which references entities from every earlier band.
     */
    int SHOWCASE = 80;

    /**
     * Final setup state: completing the primary station's wizard and adding the un-set-up station.
     */
    int SETUP_STATE = 90;

    /**
     * Profile pictures, once every account the run makes exists. Last on purpose: an earlier band
     * would leave whoever is created after it faceless, which is what happened to the association's
     * people and the un-set-up station's administrator.
     */
    int PORTRAITS = 100;

    /**
     * The states the explainer videos have to show. Last, because it hangs its cases on what
     * everything before it has already built.
     */
    int VIDEO_CASES = 110;

    /**
     * Marks everything seeded as already mailed. After every other band, so nothing seeded is left for
     * the digests to mail.
     */
    int MAILS_CAUGHT_UP = 120;

    /**
     * The band this seeder belongs to. Lower values run first; equal values run in parallel.
     *
     * @return the order value
     */
    int order();

    /**
     * Seeds this step's data.
     *
     * <p>Once per run, however many stations the run carries. Anything that hangs on a station is a
     * {@link DemoPerStationSeeder} instead and is handed the station to work on.
     *
     * @param run the shared run context carrying the results of earlier bands
     */
    void seed(DemoRunContext run);
}
