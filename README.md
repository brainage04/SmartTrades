# SmartTrades

SmartTrades is a server-side Fabric and NeoForge mod for Minecraft 26.3 that improves villager trading without requiring modded clients.

## Features

- **Maximum-level enchantments**: newly generated enchanted-book and enchanted-item outputs are raised to each enchantment's maximum level, and levels above the maximum, which a datapack can give, stay as they are
- **Book prices**: an enchanted book is priced for its maximum level using vanilla's own enchantment price, so a Sharpness V book costs what vanilla charges for Sharpness V (17 to 64 emeralds instead of the 5 to 19 for a book vanilla rolled at Sharpness I)
- **Item prices**: enchanted items keep vanilla's price, because vanilla prices an item trade by the enchantment power it rolled and not by the levels that power produces
- **Fixed-price trades**: trades that set their own price and only happen to carry enchantments are not repriced, and the `trade_rebalance` experiment's master librarian is one of them, so a Sharpness III book it lists that is raised to Sharpness V still costs what Sharpness III cost
- **Rerolling**: any player outside spectator mode, also on a vanilla client, can reroll a villager by sneak-right-clicking it with an emerald in their main hand, and the emerald is not consumed
- **Reroll rules**: a villager can be rerolled only when it is an adult whose profession has novice trades (nitwits and unemployed villagers have none), it is still a novice with zero trade experience, none of its offers have been used, none of its current offers match one of the requesting player's filters, and it is not trading with another player
- **Reroll cooldown**: a player can reroll at most once every 10 ticks (0.5 seconds), a gesture inside that cooldown does nothing, and a held sneak-use keeps rerolling at that rate
- **Blocked rerolls**: when the villager cannot be rerolled, the same gesture opens the villager's normal trading screen and still says why it could not reroll
- **Per-player filters**: persistent filters prevent rerolls when the current offers contain a desired item or enchantment (enchanted outputs by item and enchantment, other outputs by item), stored per player in the world save and never global, so `/smarttrades filter add minecraft:enchanted_book minecraft:mending` protects any Mending book
- **Client buttons**: players with SmartTrades installed on the client also get **Reroll trades** and **Toggle filter** buttons beneath the standard trading screen on servers that run it, and each button appears only when the server lets the player use its command (`reroll` or `filter toggle`)

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+

## Commands

- `/smarttrades reroll` - rerolls the villager in your open trading session
- `/smarttrades filter add <item> [enchantment]` - protects matching trade outputs
- `/smarttrades filter remove <item> [enchantment]` - removes that filter
- `/smarttrades filter toggle <item> [enchantment]` - adds or removes that filter
- `/smarttrades filter list` - lists your protected trades
- `/smarttrades filter clear` - clears your filters

## Config

Two boolean gamerules control maximum-level outputs independently, and both default to `true`.

- `/gamerule smarttrades:max_enchanted_book_trades <true|false>` - controls stored enchantments on enchanted books
- `/gamerule smarttrades:max_enchanted_item_trades <true|false>` - controls regular enchantments on enchanted items

## Compatibility

Vanilla and modded trade factories are supported as long as their outputs use standard item enchantment components.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - BrainageLib setup for local builds and GameTests, and the client scenario
