/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.finance.entity.BudgetLabel;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceOrigin;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceGuards;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService.NamedInvoice;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemMovement;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.entity.MovementState;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.MovementGuards;
import dev.chojo.ember.feature.inventory.service.ProcurementInvoiceService;
import dev.chojo.ember.feature.inventory.service.ProcurementInvoiceService.LinkedInvoice;
import dev.chojo.ember.feature.inventory.service.ProcurementService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.testtools.HttpClient;
import io.javalin.testtools.Request;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.Test;

import java.net.http.HttpRequest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static dev.chojo.ember.api.TestSessions.MEMBER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Orders over HTTP, named by the member and inventory services rather than read off their tables.
 */
class ProcurementRoutesTest {
    private static final int STATION = 3;
    private static final int INVENTORY = 5;

    @Test
    void anOrderIsListedWithItsMemberInventoryAndSizeByNameAndRefusedForNoInventory() {
        var procurements = mock(ProcurementService.class);
        var members = mock(StationMemberService.class);
        var names = mock(MemberNameResolver.class);
        var inventories = mock(InventoryService.class);
        var forMara = new Procurement(
                1,
                STATION,
                INVENTORY,
                MEMBER_ID,
                2,
                "L",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                null);
        var forTheStore = new Procurement(
                2,
                STATION,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                null);
        when(procurements.findByStation(STATION)).thenReturn(List.of(forMara, forTheStore));
        when(procurements.create(anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(forMara);
        when(procurements.create(STATION, 99, null, null, null, null, null))
                .thenThrow(InventoryRefusal.INVENTORY_NOT_HERE_ON_PROCUREMENT.raise());
        when(procurements.ownerOf(any())).thenReturn(ItemOwner.STATION);
        when(procurements.ownerOf(any(), any())).thenReturn(ItemOwner.STATION);
        when(members.findById(MEMBER_ID))
                .thenReturn(Optional.of(new StationMember(
                        MEMBER_ID,
                        STATION,
                        UUID.randomUUID(),
                        1,
                        false,
                        null,
                        "Mara",
                        StationUserType.MEMBER,
                        LocalDate.EPOCH)));
        when(names.called(MEMBER_ID)).thenReturn("Mara");
        when(inventories.findById(INVENTORY))
                .thenReturn(Optional.of(new Inventory(
                        INVENTORY,
                        STATION,
                        "Jacken",
                        InventoryType.INTERNAL,
                        true,
                        false,
                        false,
                        null,
                        null,
                        null,
                        "")));
        when(inventories.findSizes(INVENTORY)).thenReturn(List.of(new InventorySize(2, INVENTORY, "L", 0, null)));
        when(procurements.findById(1)).thenReturn(Optional.of(forMara));
        when(procurements.issueFromStock(eq(1), eq(77), any()))
                .thenThrow(InventoryRefusal.PROCUREMENT_PIECE_NOT_IN_STOCK.raise());
        var harness = RouteHarness.serving(new ProcurementRoutes(
                procurements,
                members,
                names,
                inventories,
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                mock(ProcurementInvoiceService.class),
                mock(FinanceInvoiceGuards.class)));
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));

        harness.run((server, client) -> {
            var listed = json(client.get(PREFIX + "/procurement", buyer));
            assertEquals("Mara", listed.path(0).path("memberName").asString());
            assertEquals("Jacken", listed.path(0).path("inventoryName").asString());
            assertEquals("L", listed.path(0).path("sizeLabel").asString());
            assertEquals("", listed.path(1).path("memberName").asString());
            assertEquals("STATION", listed.path(0).path("owner").asString());
            assertEquals(
                    201,
                    client.post(PREFIX + "/procurement", body("{\"inventoryId\": %d}".formatted(INVENTORY)), buyer)
                            .code());
            assertEquals(
                    InventoryRefusal.INVENTORY_NOT_HERE_ON_PROCUREMENT,
                    refusalOf(client.post(PREFIX + "/procurement", body("{\"inventoryId\": 99}"), buyer)));
            assertEquals(
                    InventoryRefusal.PROCUREMENT_PIECE_NOT_IN_STOCK,
                    refusalOf(
                            client.post(PREFIX + "/procurement/1/issue-from-stock", body("{\"itemId\": 77}"), buyer)));
        });
    }

    /** Pieces for storage reach the service as lines and come back as one order each, only for whoever may order. */
    @Test
    void piecesForStorageAreOrderedOverHttpOnlyByWhoeverMayOrder() {
        var procurements = mock(ProcurementService.class);
        var forTheStore = new Procurement(
                7,
                STATION,
                INVENTORY,
                null,
                2,
                "Vorrat",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                4500L,
                true,
                null,
                null);
        var lines = List.of(new ProcurementService.StorageLine(2, 2, 4500L));
        when(procurements.createForStorage(STATION, INVENTORY, lines, "Vorrat", null))
                .thenReturn(List.of(forTheStore, forTheStore));
        when(procurements.createForStorage(STATION, INVENTORY, List.of(), null, null))
                .thenThrow(InventoryRefusal.PROCUREMENT_BATCH_EMPTY.raise());
        when(procurements.ownerOf(any(), any())).thenReturn(ItemOwner.STATION);
        var harness = RouteHarness.serving(new ProcurementRoutes(
                procurements,
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                mock(InventoryService.class),
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                mock(ProcurementInvoiceService.class),
                mock(FinanceInvoiceGuards.class)));
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));
        String request = """
                {"inventoryId": %d, "notes": "Vorrat", "lines": [{"sizeId": 2, "quantity": 2, "priceCents": 4500}]}""".formatted(INVENTORY);

        harness.run((server, client) -> {
            var created = client.post(PREFIX + "/procurement/storage", body(request), buyer);
            assertEquals(201, created.code());
            var orders = json(created);
            assertEquals(2, orders.size());
            assertEquals(4500L, orders.path(0).path("priceCents").asLong());
            assertEquals(
                    InventoryRefusal.PROCUREMENT_BATCH_EMPTY,
                    refusalOf(client.post(
                            PREFIX + "/procurement/storage",
                            body("{\"inventoryId\": %d}".formatted(INVENTORY)),
                            buyer)));
            assertEquals(
                    403,
                    client.post(PREFIX + "/procurement/storage", body(request), reader)
                            .code());
        });
    }

    /** One invoice reaches several procurements of the caller's station; one of another station is not found. */
    @Test
    void oneInvoiceIsLinkedToSeveralProcurementsOverHttpOnlyAtTheirStation() {
        var procurements = mock(ProcurementService.class);
        var procurementInvoices = mock(ProcurementInvoiceService.class);
        var ours = forStorage(8, STATION);
        var alsoOurs = forStorage(9, STATION);
        var foreign = forStorage(10, STATION + 1);
        when(procurements.findById(8)).thenReturn(Optional.of(ours));
        when(procurements.findById(9)).thenReturn(Optional.of(alsoOurs));
        when(procurements.findById(10)).thenReturn(Optional.of(foreign));
        when(procurements.ownerOf(any(), any())).thenReturn(ItemOwner.STATION);
        when(procurementInvoices.linkedInvoices(any())).thenReturn(Map.of());
        var harness = RouteHarness.serving(new ProcurementRoutes(
                procurements,
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                mock(InventoryService.class),
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                procurementInvoices,
                mock(FinanceInvoiceGuards.class)));
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));

        harness.run((server, client) -> {
            var linked = client.put(
                    PREFIX + "/procurement/invoice", body("{\"procurementIds\": [8, 9, 8], \"invoiceId\": 21}"), buyer);
            assertEquals(200, linked.code());
            assertEquals(2, json(linked).size());
            verify(procurementInvoices).linkAll(any(), eq(List.of(ours, alsoOurs)), eq(21));
            assertEquals(
                    GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                    refusalOf(client.put(
                            PREFIX + "/procurement/invoice",
                            body("{\"procurementIds\": [8, 10], \"invoiceId\": 21}"),
                            buyer)));
        });
    }

    /** An open procurement for storage, at the given station. */
    private static Procurement forStorage(int id, int stationId) {
        return new Procurement(
                id,
                stationId,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                null);
    }

    @Test
    void aSwapIsOrderedForOverHttpOnlyByWhoeverMayOrder() {
        var procurements = mock(ProcurementService.class);
        var inventories = mock(InventoryService.class);
        var forTheSwap = new Procurement(
                4,
                STATION,
                INVENTORY,
                null,
                null,
                "Zu klein",
                Instant.EPOCH,
                null,
                31,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                null);
        when(procurements.createForSwap(STATION, 31)).thenReturn(forTheSwap);
        when(procurements.createForSwap(STATION, 32)).thenThrow(InventoryRefusal.MOVEMENT_REPLACEMENT_IN_STOCK.raise());
        when(procurements.waitingSwapOf(forTheSwap))
                .thenReturn(Optional.of(new ItemMovement(
                        31,
                        STATION,
                        MovementPurpose.EXCHANGE,
                        null,
                        null,
                        null,
                        null,
                        null,
                        INVENTORY,
                        null,
                        null,
                        MovementState.OPEN,
                        "Zu klein",
                        null,
                        Instant.EPOCH,
                        Instant.EPOCH,
                        null,
                        null,
                        false)));
        var harness = RouteHarness.serving(new ProcurementRoutes(
                procurements,
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                inventories,
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                mock(ProcurementInvoiceService.class),
                mock(FinanceInvoiceGuards.class)));
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));

        harness.run((server, client) -> {
            var ordered = client.post(PREFIX + "/movements/31/procure", body("{}"), buyer);
            assertEquals(201, ordered.code());
            assertEquals(31, json(ordered).path("movementId").asInt(), "the order names the swap it waits for");
            assertEquals(
                    InventoryRefusal.MOVEMENT_REPLACEMENT_IN_STOCK,
                    refusalOf(client.post(PREFIX + "/movements/32/procure", body("{}"), buyer)));
            assertEquals(
                    403,
                    client.post(PREFIX + "/movements/31/procure", body("{}"), reader)
                            .code());
        });
    }

    @Test
    void anOrderIsMarkedOrderedAndPlannedOverHttpOnlyByWhoeverMayOrderAndOnlyAtItsStation() {
        var procurements = mock(ProcurementService.class);
        var ours = new Procurement(
                4,
                STATION,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                null);
        var theirs = new Procurement(
                6,
                999,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                null);
        when(procurements.findById(4)).thenReturn(Optional.of(ours));
        when(procurements.findById(6)).thenReturn(Optional.of(theirs));
        var harness = RouteHarness.serving(new ProcurementRoutes(
                procurements,
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                mock(InventoryService.class),
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                mock(ProcurementInvoiceService.class),
                mock(FinanceInvoiceGuards.class)));
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));

        harness.run((server, client) -> {
            assertEquals(
                    204,
                    client.put(PREFIX + "/procurement/4/ordered", body(""), buyer)
                            .code());
            verify(procurements).setOrdered(4, MEMBER_ID);
            assertEquals(
                    204,
                    client.delete(PREFIX + "/procurement/4/ordered", null, buyer)
                            .code());
            verify(procurements).setOrdered(4, null);
            assertEquals(
                    404,
                    client.put(PREFIX + "/procurement/6/ordered", body(""), buyer)
                            .code());
            assertEquals(
                    404,
                    client.delete(PREFIX + "/procurement/6/ordered", null, buyer)
                            .code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/procurement/4/ordered", body(""), reader)
                            .code());
            assertEquals(
                    403,
                    client.delete(PREFIX + "/procurement/4/ordered", null, reader)
                            .code());
        });
    }

    /**
     * An order shows its price to every reader, and its invoice in full only to a reader of that invoice; anybody else
     * sees its state alone. Only whoever may order sets a price or names an invoice.
     */
    @Test
    void anOrderShowsItsInvoiceInFullOnlyToItsReaders() {
        var procurements = mock(ProcurementService.class);
        var procurementInvoices = mock(ProcurementInvoiceService.class);
        var bought = new Procurement(
                4,
                STATION,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                21,
                3_333L,
                false,
                null,
                null);
        var keptElsewhere = new Procurement(
                5,
                STATION,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                22,
                null,
                false,
                null,
                null);
        var invoice = invoiceOf(21, 10_000L);
        var hidden = invoiceOf(22, 500L);
        when(procurements.findByStation(STATION)).thenReturn(List.of(bought, keptElsewhere));
        when(procurements.findById(4)).thenReturn(Optional.of(bought));
        when(procurements.ownerOf(any())).thenReturn(ItemOwner.STATION);
        when(procurementInvoices.linkedInvoices(any()))
                .thenReturn(Map.of(
                        21, new LinkedInvoice(new NamedInvoice(invoice, true), 3),
                        22, new LinkedInvoice(new NamedInvoice(hidden, false), 1)));
        var harness = RouteHarness.serving(new ProcurementRoutes(
                procurements,
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                mock(InventoryService.class),
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                procurementInvoices,
                mock(FinanceInvoiceGuards.class)));
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));

        harness.run((server, client) -> {
            var listed = json(client.get(PREFIX + "/procurement", reader));
            assertEquals(3333, listed.path(0).path("priceCents").asInt());
            assertEquals("OPEN", listed.path(0).path("invoice").path("status").asString());
            assertEquals(
                    "RE-21",
                    listed.path(0).path("invoice").path("invoiceNumber").asString());
            assertEquals(
                    10_000, listed.path(0).path("invoice").path("amountCents").asInt());
            assertEquals(3, listed.path(0).path("invoice").path("procurements").asInt());
            var withheld = listed.path(1).path("invoice");
            assertEquals("OPEN", withheld.path("status").asString());
            assertFalse(withheld.path("readable").asBoolean());
            assertTrue(withheld.path("id").isNull());
            assertTrue(withheld.path("invoiceNumber").isNull());
            assertTrue(withheld.path("counterpartyName").isNull());
            assertTrue(withheld.path("amountCents").isNull());

            assertEquals(
                    204,
                    client.put(PREFIX + "/procurement/4/price", body("{\"priceCents\": 1200}"), buyer)
                            .code());
            verify(procurementInvoices).setPrice(bought, 1_200L);
            assertEquals(
                    403,
                    client.put(PREFIX + "/procurement/4/price", body("{\"priceCents\": 1200}"), reader)
                            .code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/procurement/4/invoice", body("{\"invoiceId\": 21}"), reader)
                            .code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/procurement/4/invoice", body("{\"invoiceId\": 21}"), buyer)
                            .code());
            verify(procurementInvoices).link(any(), eq(bought), eq(21));
            assertEquals(
                    204,
                    client.delete(PREFIX + "/procurement/4/invoice", null, buyer)
                            .code());
            verify(procurementInvoices).unlink(bought);
        });
    }

    /**
     * The invoice of an order is handed in as a file, and the orders of an invoice are listed to those who see orders.
     * Both need the finances and the procurements switched on; with the finances off, naming and handing in an invoice
     * answer as not being there.
     */
    @Test
    void anInvoiceIsHandedInAndListsItsOrdersOnlyWhereBothModulesRun() {
        var procurements = mock(ProcurementService.class);
        var procurementInvoices = mock(ProcurementInvoiceService.class);
        var invoiceGuards = mock(FinanceInvoiceGuards.class);
        var bought = new Procurement(
                4,
                STATION,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                21,
                3_333L,
                false,
                null,
                null);
        when(procurements.findById(4)).thenReturn(Optional.of(bought));
        when(procurements.ownerOf(any())).thenReturn(ItemOwner.STATION);
        when(procurementInvoices.linkedInvoices(any())).thenReturn(Map.of());
        when(procurementInvoices.onInvoice(STATION, 21)).thenReturn(List.of(bought));
        when(invoiceGuards.requireInvoice(any(StationSession.class), eq(21)))
                .thenReturn(new InvoiceView(
                        invoiceOf(21, 10_000L),
                        "",
                        "",
                        "",
                        0,
                        null,
                        null,
                        null,
                        null,
                        false,
                        false,
                        InvoiceOrigin.UPLOADED,
                        null,
                        List.of(),
                        List.of()));
        when(invoiceGuards.requireInvoice(nullable(FinanceActor.class), eq(21)))
                .thenReturn(new InvoiceView(
                        invoiceOf(21, 10_000L),
                        "",
                        "",
                        "",
                        0,
                        null,
                        null,
                        null,
                        null,
                        false,
                        false,
                        InvoiceOrigin.UPLOADED,
                        null,
                        List.of(),
                        List.of()));
        var inventories = mock(InventoryService.class);
        when(inventories.findById(INVENTORY))
                .thenReturn(Optional.of(new Inventory(
                        INVENTORY,
                        STATION,
                        "Jacken",
                        InventoryType.INTERNAL,
                        true,
                        false,
                        false,
                        null,
                        null,
                        null,
                        "")));
        var routes = new ProcurementRoutes(
                procurements,
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                inventories,
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                procurementInvoices,
                invoiceGuards);
        var harness = RouteHarness.serving(routes);
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));
        var member = harness.as(TestSessions.member(STATION));

        harness.run((server, client) -> {
            assertEquals(201, handIn(client, buyer).code());
            verify(procurementInvoices).handIn(any(), eq(bought), any(), any());
            assertEquals(403, handIn(client, reader).code());

            var listed = json(client.get(PREFIX + "/finance/invoices/21/procurements", reader));
            assertEquals(4, listed.path(0).path("id").asInt());
            assertEquals("Jacken", listed.path(0).path("inventoryName").asString());
            assertEquals(3333, listed.path(0).path("priceCents").asInt());
            assertEquals(
                    200,
                    client.get(PREFIX + "/finance/invoices/21/procurements", buyer)
                            .code());
            assertEquals(
                    403,
                    client.get(PREFIX + "/finance/invoices/21/procurements", member)
                            .code());
        });

        var withoutFinances = RouteHarness.serving(routes).withModulesOff(StationModule.FINANCE);
        var offBuyer = withoutFinances.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        withoutFinances.run((server, client) -> {
            assertEquals(
                    GeneralRefusal.MODULE_SWITCHED_OFF,
                    refusalOf(client.put(PREFIX + "/procurement/4/invoice", body("{\"invoiceId\": 21}"), offBuyer)));
            assertEquals(GeneralRefusal.MODULE_SWITCHED_OFF, refusalOf(handIn(client, offBuyer)));
            assertEquals(
                    GeneralRefusal.MODULE_SWITCHED_OFF,
                    refusalOf(client.get(PREFIX + "/finance/invoices/21/procurements", offBuyer)));
            assertEquals(
                    204,
                    client.put(PREFIX + "/procurement/4/price", body("{\"priceCents\": 100}"), offBuyer)
                            .code());
        });
        var withoutProcurements = RouteHarness.serving(routes).withModulesOff(StationModule.INVENTORY_PROCUREMENT);
        var offReader = withoutProcurements.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));
        withoutProcurements.run((server, client) -> assertEquals(
                GeneralRefusal.MODULE_SWITCHED_OFF,
                refusalOf(client.get(PREFIX + "/finance/invoices/21/procurements", offReader))));
    }

    /**
     * An order names its budget by name only to a reader of that budget, and of the reimbursement that paid for it only
     * whether it is paid. Whoever may order chooses the budget and links or unlinks the reimbursement; readers of orders
     * do neither, an order of another station is not there, and with the finances off choosing and linking answer as
     * switched off while unlinking still works.
     */
    @Test
    void anOrderShowsItsBudgetAndReimbursementByReach() {
        var procurements = mock(ProcurementService.class);
        var procurementInvoices = mock(ProcurementInvoiceService.class);
        var reimbursed = new Procurement(
                4,
                STATION,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                4_500L,
                false,
                7,
                9);
        var hiddenBudget = new Procurement(
                5,
                STATION,
                INVENTORY,
                null,
                null,
                "",
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                8,
                null);
        when(procurements.findByStation(STATION)).thenReturn(List.of(reimbursed, hiddenBudget));
        when(procurements.findById(4)).thenReturn(Optional.of(reimbursed));
        when(procurements.findById(6))
                .thenReturn(Optional.of(new Procurement(
                        6,
                        STATION + 1,
                        INVENTORY,
                        null,
                        null,
                        "",
                        Instant.EPOCH,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        false,
                        null,
                        null)));
        when(procurements.ownerOf(any())).thenReturn(ItemOwner.STATION);
        when(procurementInvoices.financesOn(any())).thenReturn(true);
        when(procurementInvoices.budgetLabels(any(), any()))
                .thenReturn(Map.of(7, new BudgetLabel(7, "Westen", "Ausrüstung", 2026)));
        when(procurementInvoices.reimbursementsPaid(any(), any())).thenReturn(Map.of(9, true));
        var routes = new ProcurementRoutes(
                procurements,
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                mock(InventoryService.class),
                mock(MemberIdentityFactory.class),
                mock(MovementGuards.class),
                procurementInvoices,
                mock(FinanceInvoiceGuards.class));
        var harness = RouteHarness.serving(routes);
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));

        harness.run((server, client) -> {
            var listed = json(client.get(PREFIX + "/procurement", reader));
            var named = listed.path(0).path("budget");
            assertTrue(named.path("readable").asBoolean());
            assertEquals(7, named.path("budgetId").asInt());
            assertEquals("Westen", named.path("name").asString());
            assertEquals("Ausrüstung", named.path("categoryName").asString());
            assertTrue(listed.path(0).path("reimbursement").path("paid").asBoolean());
            assertEquals(1, listed.path(0).path("reimbursement").size(), "nothing beyond whether it is paid");
            var hidden = listed.path(1).path("budget");
            assertFalse(hidden.path("readable").asBoolean());
            assertTrue(hidden.path("budgetId").isNull());
            assertTrue(hidden.path("name").isNull());
            assertTrue(listed.path(1).path("reimbursement").isNull());

            assertEquals(
                    403,
                    client.put(PREFIX + "/procurement/4/budget", body("{\"budgetId\": 7}"), reader)
                            .code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/procurement/4/budget", body("{\"budgetId\": 7}"), buyer)
                            .code());
            verify(procurementInvoices).chooseBudget(any(), eq(reimbursed), eq(7));
            assertEquals(
                    200,
                    client.get(PREFIX + "/procurement/budget-choices", buyer).code());
            assertEquals(
                    403,
                    client.get(PREFIX + "/procurement/budget-choices", reader).code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/procurement/reimbursement-choices", buyer)
                            .code());
            assertEquals(
                    403,
                    client.get(PREFIX + "/procurement/reimbursement-choices", reader)
                            .code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/procurement/4/reimbursement", body("{\"reimbursementId\": 9}"), reader)
                            .code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/procurement/4/reimbursement", body("{\"reimbursementId\": 9}"), buyer)
                            .code());
            verify(procurementInvoices).linkReimbursement(any(), eq(reimbursed), eq(9));
            assertEquals(
                    204,
                    client.delete(PREFIX + "/procurement/4/reimbursement", null, buyer)
                            .code());
            verify(procurementInvoices).unlinkReimbursement(reimbursed);

            assertEquals(
                    404,
                    client.put(PREFIX + "/procurement/6/budget", body("{\"budgetId\": 7}"), buyer)
                            .code());
            assertEquals(
                    404,
                    client.put(PREFIX + "/procurement/6/reimbursement", body("{\"reimbursementId\": 9}"), buyer)
                            .code());
            assertEquals(
                    404,
                    client.delete(PREFIX + "/procurement/6/reimbursement", null, buyer)
                            .code());
        });

        var withoutFinances = RouteHarness.serving(routes).withModulesOff(StationModule.FINANCE);
        var offBuyer = withoutFinances.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));
        withoutFinances.run((server, client) -> {
            assertEquals(
                    GeneralRefusal.MODULE_SWITCHED_OFF,
                    refusalOf(client.put(PREFIX + "/procurement/4/budget", body("{\"budgetId\": 7}"), offBuyer)));
            assertEquals(
                    GeneralRefusal.MODULE_SWITCHED_OFF,
                    refusalOf(client.get(PREFIX + "/procurement/reimbursement-choices", offBuyer)));
            assertEquals(
                    GeneralRefusal.MODULE_SWITCHED_OFF,
                    refusalOf(client.put(
                            PREFIX + "/procurement/4/reimbursement", body("{\"reimbursementId\": 9}"), offBuyer)));
            assertEquals(
                    204,
                    client.delete(PREFIX + "/procurement/4/reimbursement", null, offBuyer)
                            .code(),
                    "letting a reimbursement go needs no finances");
        });
    }

    /** Hands in an invoice file for order 4 as a multipart form. */
    private static Response handIn(HttpClient client, Consumer<Request.Builder> as) {
        String boundary = "ember-procurement-invoice";
        String form = ("--%s\r\nContent-Disposition: form-data; name=\"file\"; filename=\"rechnung.pdf\"\r\n"
                        + "Content-Type: application/pdf\r\n\r\n%%PDF-1.4\n%%%%EOF\n\r\n--%s--\r\n")
                .formatted(boundary, boundary);
        return client.request(PREFIX + "/procurement/4/invoice", request -> {
            as.accept(request);
            request.header("Content-Type", "multipart/form-data; boundary=" + boundary);
            request.post(HttpRequest.BodyPublishers.ofString(form));
        });
    }

    private static FinanceInvoice invoiceOf(int id, long amountCents) {
        return new FinanceInvoice(
                id,
                STATION,
                id,
                InvoiceDirection.INCOMING,
                InvoiceStatus.OPEN,
                1,
                null,
                1,
                null,
                null,
                "Lieferant",
                "RE-" + id,
                null,
                null,
                amountCents,
                null,
                null,
                "",
                null,
                null,
                false,
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                1,
                0,
                false);
    }
}
