/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.cluster;

import com.google.inject.AbstractModule;
import com.google.inject.multibindings.Multibinder;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.feature.cluster.route.ClusterFieldRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterFieldSetRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterGovernanceRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterInventoryRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterInventoryTagRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterMemberManagementRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterMemberRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterMemberRuleRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterNotificationRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterStationGroupRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterStationRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterStorageBackendRoutes;
import dev.chojo.ember.feature.cluster.route.ClusterStorageRoutes;
import dev.chojo.ember.feature.cluster.route.StationClusterRoutes;

/**
 * The cluster's own wiring, kept beside the station's rather than folded into it.
 *
 * <p>A cluster is a whole second context with its own members, permissions and screens. Binding it here means
 * the set of things that arrive with a cluster is one file rather than a scatter of lines through the module
 * that wires everything else.
 */
public class ClusterModule extends AbstractModule {

    @Override
    protected void configure() {
        Multibinder<Routes> routesBinder = Multibinder.newSetBinder(binder(), Routes.class);
        routesBinder.addBinding().to(ClusterRoutes.class);
        routesBinder.addBinding().to(ClusterStationRoutes.class);
        routesBinder.addBinding().to(ClusterGovernanceRoutes.class);
        routesBinder.addBinding().to(ClusterStationGroupRoutes.class);
        routesBinder.addBinding().to(ClusterStorageBackendRoutes.class);
        routesBinder.addBinding().to(ClusterStorageRoutes.class);
        routesBinder.addBinding().to(ClusterMemberRoutes.class);
        routesBinder.addBinding().to(ClusterMemberManagementRoutes.class);
        routesBinder.addBinding().to(ClusterMemberRuleRoutes.class);
        routesBinder.addBinding().to(ClusterFieldRoutes.class);
        routesBinder.addBinding().to(ClusterFieldSetRoutes.class);
        routesBinder.addBinding().to(ClusterInventoryRoutes.class);
        routesBinder.addBinding().to(ClusterInventoryTagRoutes.class);
        routesBinder.addBinding().to(ClusterNotificationRoutes.class);
        routesBinder.addBinding().to(StationClusterRoutes.class);
    }
}
