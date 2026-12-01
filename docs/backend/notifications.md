# Adding a notification type

A notification reaches members in the inbox, by push, by mail digest and in feeds. Every type is one
`NotificationType` constant with a parameter record, texts in two languages and a link to the page
where the reader acts on it.

Worked example: `PIECE_DAMAGED` and `PIECE_LOST`, raised when a piece of gear is newly marked damaged
or lost. Paths below are relative to `src/main/java/dev/chojo/ember` unless they start with
`frontend/` or `src/`.

## How it flows

```
service changes something
  -> Transactions.afterCommit(() -> eventBus.publish(new SomeEvent(...)))
    -> SomeEventHandler.handle(event)
      -> notifier.notify(audience, NotificationType.X, NotificationData.of(params, link), delivery)
```

The service only states what happened. Who hears about it, and how, is decided in the handler.

## Checklist

### Backend

1. **Event record** in `event/events/`, implementing `DomainEvent`. Carry ids and the few values the
   handler cannot look up cheaply. Example: `event/events/PieceMarked.java`.
2. **Publish** from the one service method every path goes through, and only when the state actually
   changes (newly damaged, not a changed note). Inside a transaction, publish through
   `Transactions.afterCommit`, so a rolled back write notifies nobody. Example:
   `ItemDefectService.markDamaged` and `ItemCustodyService.markLost`.
   - Find every caller first: a check, a return, a self-check and a route may all mark the same thing.
     Publishing in the shared service covers them all.
3. **Parameter record** in `feature/notifications/entity/NotificationParams.java`. Its fields are the
   placeholders of the texts. Example: `record PieceDamaged(String pieceName, String inventoryName)`.
4. **Type constant** in `feature/notifications/entity/NotificationType.java`:
   `PIECE_DAMAGED(NotificationParams.PieceDamaged.class, "notification.pieceDamaged", StationModule.INVENTORY)`.
   - The third argument is the module. With the module switched off, nothing is written and old
     notifications of the type are hidden. Leave it out only for types that belong to no module
     (account, members, cluster, system).
5. **Handler** in `feature/<feature>/handler/`, implementing `DomainEventHandler<YourEvent>`. Bind it in
   `EmberModule` with `eventBinder.addBinding().to(YourHandler.class)`. Example:
   `feature/inventory/handler/PieceMarkedHandler.java`.
6. **Audience.** Use `StationAudience` (or `ClusterAudience`):
   - `holders(stationId, permission)` for everyone who may act, combined with `and(...)` where more
     than one permission can act. Several permissions mean "any one of them".
   - `member(id)`, `members(ids)`, `household(ids)` (members and their guardians), `guardiansOf(ids)`.
   - `except(actorId)` leaves out the member who caused it.
   - **Scope by the permission needed to act on the matter.** A damaged piece goes to inventory editors
     and checkers, because those may repair it; a lost piece goes to editors, because they book it as
     replaced or found again. Match the permissions that gate the linked page and its actions.
7. **Delivery.** `EVERY_TIME` writes one notification per call. `ONCE_WHILE_UNREAD` skips readers who
   still have an unread one with the same type and data, for things that repeat.
8. **Link.** `new NotificationData.NotificationLink("route-name", Map.of(...))`. The route name is the
   Nuxt page name. Add it to the table in `feature/notifications/service/NotificationPages.java`;
   `NotificationPagesTest` fails for a route the backend writes that is not in the table.
9. **Feed details** (optional) in the feature's `FeedDetails` contributor, e.g.
   `feature/inventory/service/InventoryFeedDetails.java`: extra lines for RSS and Atom readers.
10. **Texts** in `src/main/resources/i18n/notifications_de.json` and `notifications_en.json`, three
    keys per type:
    - `feedTitle.<TYPE>`: the short title, e.g. `"Beschädigt: {pieceName}"`
    - `category.<TYPE>`: the category name, e.g. `"Beschädigtes Material"`
    - `message.notification.<key>`: the full sentence, e.g.
      `"{pieceName} aus {inventoryName} ist als beschädigt markiert"`

    `NotificationMessagesTest` checks that every type has all three in both languages with the same
    placeholders.
11. **API types.** Run `./toolchain.sh api-types`; it rewrites `src/main/resources/api/openapi.json`
    and `frontend/src/api/generated/schema.ts`.

### Frontend

1. **Icon** in `frontend/src/components/notifications/NotificationRow.vue` (`typeIcons`). The icon must
   be registered in `frontend/src/plugins/fontawesome.ts`. Reusing the icon of the linked page's
   sidebar entry keeps them recognisable.
2. **Texts** in `frontend/src/i18n/de-DE.ts`: the message under `notification.<key>` and the type label
   under `notification.typeLabel.<TYPE>`.
3. **Settings row** (when members should be able to switch the type off) in
   `frontend/src/views/stationview/profile/settingsview/NotificationsSection.vue`, with a label and a
   hint in `userSettings`. The server sends only the types offered at the station, so a row for a
   switched-off module disappears by itself.

### Tests

- Handler: `src/test/java/dev/chojo/ember/event/DomainEventHandlerTest.java` (suite `testOther`). Check
  the audience, type, link and delivery with a mocked `Notifier`.
- Publishing: the service test with a mocked `DomainEventBus`; check it publishes once on the change
  and not again on a repeat. Examples: `ItemDefectServiceTest.aNewlyDamagedPieceIsAnnouncedOnce`,
  `ItemCustodyServiceTest.aNewlyLostPieceIsAnnouncedOnceToItsStation`.
- A new constructor argument on a service ripples into the tests that build it by hand. Search for
  `new YourService(` under `src/test`, including `RepositoryTestBase`.

### Help centre

- The feature's help page gets one sentence on who receives the notification.

## Traps

- **Publishing in a route** misses every other path to the same change. Publish in the service.
- **Publishing before commit** notifies about writes that later roll back.
- **Forgetting `except(actor)`**: the member who did it gets told about their own action.
- **A link without a page entry** in `NotificationPages` fails a test, and a link to a page the
  audience may not open sends people to an error. Keep the audience inside the page's permissions.
- **Bulk changes** (a check marking many pieces) send one notification per change with `EVERY_TIME`.
  Decide on purpose between one per item and `ONCE_WHILE_UNREAD`.
