# Remove protected trades

Players can remove one exact match or clear the entire list.

## Sub-features

- `remove` targets one combination.
- `clear` distinguishes empty and populated lists.

## How to get to it (user POV)

Run `/smarttrades filter remove minecraft:enchanted_book minecraft:mending` or `/smarttrades filter clear`.

## Driving it with the Fabric server

Preconditions: Finish both plain book toggles.

- **Remove.** Removing Mending returns `1`. Clearing immediately returns `0`.
- **Clear.** Run `/smarttrades filter add minecraft:book` then `/smarttrades filter clear`. Require `1` for the clear.

## Gotchas

Cleanup empties both lists. A later empty world cannot prove the command worked.
