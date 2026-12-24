# SmartTrades

SmartTrades is a server-side Fabric and NeoForge mod for Minecraft 26.3 that improves villager trading without requiring modded clients.

## Features

- **Maximum-level enchantments**: newly generated enchanted-book and enchanted-item outputs are raised to each enchantment's maximum level, and levels above the maximum, which a datapack can give, stay as they are
- **Book prices**: an enchanted book is priced for its maximum level using vanilla's own enchantment price, so a Sharpness V book costs what vanilla charges for Sharpness V (17 to 64 emeralds instead of the 5 to 19 for a book vanilla rolled at Sharpness I)
- **Item prices**: enchanted items keep vanilla's price, because vanilla prices an item trade by the enchantment power it rolled and not by the levels that power produces
- **Fixed-price trades**: trades that set their own price and only happen to carry enchantments are not repriced, and the `trade_rebalance` experiment's master librarian is one of them, so a Sharpness III book it lists that is raised to Sharpness V still costs what Sharpness III cost
- **Rerolling**: any player outside spectator mode, also on a vanilla client, can reroll a villager by sneak-right-clicking it with an emerald in their main hand, and the emerald is not consumed
- **Reroll rules**: a villager can be rerolled only when it is an adult whose profession has novice trades (nitwits and unemployed villagers have none), it is still a novice with zero trade experience, none of its offers have been used, none of its current offers are protected for the requesting player, and it is not trading with another player
- **Reroll cooldown**: a player can reroll at most once every 10 ticks (0.5 seconds), a gesture inside that cooldown does nothing, and a held sneak-use keeps rerolling at that rate
- **Blocked rerolls**: when the villager cannot be rerolled, the same gesture opens the villager's normal trading screen and still says why it could not reroll, with a link that removes the protection when a protected trade is the reason
- **Per-player filters**: persistent filters prevent rerolls when the current offers contain a desired item or enchantment (enchanted outputs by item and enchantment, other outputs by item), stored per player and kept across worlds, so `/smarttrades filter add minecraft:enchanted_book minecraft:mending` protects any Mending book
- **Protected from the start**: enchanted books with one of 15 widely wanted enchantments, such as Mending, Unbreaking or Sharpness, at its highest level block rerolls for every player, and each player can remove any of them for themselves
- **First use**: the first time a player trades with or rerolls a villager, chat lists those enchantments and how to change them
- **Client buttons**: players with SmartTrades installed on the client also get **Reroll trades** and **Toggle filter** buttons beneath the standard trading screen on servers that run it, and each button appears only while the server lets the player use its command (`reroll` or `filter toggle`)

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+
- [BrainageLib](https://github.com/brainage04/BrainageLib) 3.0.0+ and below 4.0.0 ([download the latest release](https://github.com/brainage04/BrainageLib/releases/latest))

## Commands

- `/smarttrades help` - shows the command summary
- `/smarttrades reroll` - rerolls the villager in your open trading session
- `/smarttrades filter <add|remove|toggle> <item> [enchantment]` - protects trade outputs, or removes or flips that filter
- `/smarttrades filter <list|clear>` - lists or clears your protected trades
- `/smarttrades config [status]` - shows every setting
- `/smarttrades config <setting> [status]` - shows one setting
- `/smarttrades config <setting> <enable|disable|toggle>` - changes a setting and saves it
- `/smarttrades config reload` - reloads both config files

The `config` commands are for operators (level 2 or higher). In single-player, you can use them in your own world with cheats off.

Listed in [BrainageLib's](https://github.com/brainage04/BrainageLib#commands) `/brainagelib` help and first-join notice.

## Config

`config/smarttrades.json` holds the settings. The first two are enabled by default.

- **max_enchanted_book_trades**: stored enchantments on enchanted books are raised to their maximum level
- **max_enchanted_item_trades**: regular enchantments on enchanted items are raised to their maximum level
- **default_protected_enchantments**: the enchantment IDs that are protected for every player on enchanted books at their highest level, by default Mending, Unbreaking, Protection, Feather Falling, Sharpness, Smite, Looting, Power, Infinity, Efficiency, Fortune, Silk Touch, Respiration, Aqua Affinity and Depth Strider. Edit the list, then run `/smarttrades config reload`

Each player's filters and removed defaults are stored in `config/smarttrades-players.json`.

## Compatibility

Vanilla and modded trade factories are supported as long as their outputs use standard item enchantment components.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - BrainageLib setup for local builds and GameTests, and the client scenario
