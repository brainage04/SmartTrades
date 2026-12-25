# SmartTrades

SmartTrades is a server-side Fabric and NeoForge mod for Minecraft 26.3 that improves villager trading without requiring modded clients.

## Features

- **Maximum-level enchantments**: newly generated enchanted-book and enchanted-item outputs are raised to each enchantment's maximum level, and levels above the maximum, which a datapack can give, stay as they are
- **Book prices**: an enchanted book is priced for its maximum level using vanilla's own enchantment price, so a Sharpness V book costs what vanilla charges for Sharpness V (17 to 64 emeralds instead of the 5 to 19 for a book vanilla rolled at Sharpness I)
- **Item prices**: enchanted items keep vanilla's price, or cost more for their raised levels when an operator turns on `raise_enchanted_item_prices`: an item then costs its own price plus the enchanting level that its raised enchantments need, up to 64 emeralds, so a Sharpness V diamond sword costs 53 emeralds instead of 13 to 27
- **Fixed-price trades**: trades that set their own price and only happen to carry enchantments are not repriced, and the `trade_rebalance` experiment's master librarian is one of them, so a Sharpness III book it lists that is raised to Sharpness V still costs what Sharpness III cost
- **Rerolling**: any player outside spectator mode, also on a vanilla client, can reroll a villager by sneak-right-clicking it with an emerald in their main hand, and the emerald is not consumed
- **What changed**: after a reroll, chat shows each trade as it was and as it is now, with the enchantment, its level and the price, and pointing at a trade shows the whole item
- **Reroll rules**: a villager can be rerolled only when it is an adult whose profession has novice trades (nitwits and unemployed villagers have none), it is still a novice with zero trade experience, none of its offers have been used, none of its current offers are on that player's keep list, and it is not trading with another player
- **Reroll cooldown**: a player can reroll at most once every 10 ticks (0.5 seconds), a click inside that cooldown does nothing, and holding the use key keeps rerolling at that rate
- **Blocked rerolls**: when a villager cannot be rerolled, chat says why, and names the trade when it is on your keep list, with a link that takes it off the list. Sneak-right-clicking with an emerald never opens the trades
- **Keep list**: a reroll stops when the villager offers something on your keep list (enchanted outputs by item and enchantment, other outputs by item), which is stored per player and kept across worlds, so `/smarttrades filter add minecraft:enchanted_book minecraft:mending` keeps any Mending book
- **On the list from the start**: enchanted books with one of 15 widely wanted enchantments, such as Mending, Unbreaking or Sharpness, at its highest level are on every player's keep list, and each player can take any of them off their own
- **First use**: the first time a player trades with or rerolls a villager, chat lists those enchantments and how to change them
- **Client buttons**: players with SmartTrades installed on the client also get **Reroll trades** and **Toggle filter** buttons beneath the standard trading screen on servers that run it, and each button appears only while the server lets the player use its command (`reroll` or `filter toggle`)

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+
- [BrainageLib](https://github.com/brainage04/BrainageLib) 3.3.0+ and below 4.0.0 ([download the latest release](https://github.com/brainage04/BrainageLib/releases/latest))

## Commands

- `/smarttrades help` - shows the command summary
- `/smarttrades reroll` - rerolls the villager in your open trading session
- `/smarttrades filter <add|remove|toggle> <item> [enchantment]` - puts a trade on your keep list, takes it off, or switches between the two
- `/smarttrades filter <list|clear>` - shows or empties your keep list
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
- **raise_enchanted_item_prices**: enchanted items cost more emeralds when `max_enchanted_item_trades` raises their levels, off by default
- **default_protected_enchantments**: the enchantment IDs that start on every player's keep list, for enchanted books at their highest level, by default Mending, Unbreaking, Protection, Feather Falling, Sharpness, Smite, Looting, Power, Infinity, Efficiency, Fortune, Silk Touch, Respiration, Aqua Affinity and Depth Strider. Edit the list, then run `/smarttrades config reload`

Each player's keep list is stored in `config/smarttrades-players.json`.

## Compatibility

Vanilla and modded trade factories are supported as long as their outputs use standard item enchantment components.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - BrainageLib setup for local builds and GameTests, and the client scenario
