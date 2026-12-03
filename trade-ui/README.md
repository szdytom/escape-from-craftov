# Trade UI

Trade UI is a standalone Minecraft 1.21.1 mod for NeoForge 21.1.268. It provides a client shop screen and a server API for other mods and modpacks. Install it on both the client and the server. As a standalone library it requires a shop provider to supply offers and an entrance to open them.

## Opening a shop

In a server-side interaction handler, pass a `TradeShop` implementation and an access predicate to `TradeUi.open`. A shop can serve several entrances, and each entrance can resolve a different shop using its own world data.

```java
TradeUi.open(player, shop, viewer -> entrance.isAlive()
        && viewer.level() == entrance.level()
        && viewer.distanceToSqr(entrance) < 64);
```

The access check also runs while the screen is open and when the player submits an order. For a block entrance, capture its dimension, position and expected block state. If an entrance stores a shop ID, resolve the ID to a provider in your mod's server code before calling `open`.

## Providing trades

- Implement `title()` and `view(player)`. A view lists visible offers, displayed account balances, and resale quotes for the player's main inventory. Offer IDs must stay stable for the lifetime of the offer. Supply a single item as an icon and describe the batch with `itemsPerBundle`. Use `maxBundles` to cap purchases of limited stock or variable-price offers.
- Implement `buy(player, offer, bundles)` and `sell(player, selections)`. These run on the server thread. Trade UI checks the open session, access, quantity and current quote before invoking the provider. The provider owns funds, stock, delivery and persistence. Validate remaining conditions before writing to state, and either complete the order or return a rejection without changing state.
- Account balances and prices use nonnegative integer units. The provider can use shared or individual accounts. Use a null `saleAccount` for a purchase-only shop. A resale quote uses a main-inventory slot index. A `pricePerItem` of `-1` marks an item as protected and `0` permits recycling without payment.
- Views are snapshots. Treat the published components and item stacks as read-only. Trade UI refreshes the open view periodically. If a teammate changes the quote or the player's selected stack changes, the updated quote has to be reviewed before settlement.
- `TradeInventory.tryGive` can deliver purchases atomically across main-inventory stacks. The return value reports whether the entire quantity fit.

Build the standalone library with `../gradlew -p . build` from this directory, or use `./gradlew :trade-ui:build` at the root. Craftov Core's `BaseShop` provides a working example that uses an existing economy. [MIT license](LICENSE)
