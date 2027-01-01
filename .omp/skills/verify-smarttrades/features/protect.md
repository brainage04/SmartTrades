# Protect a Mending book

A player can save a Mending filter without changing another player's list.

## Sub-features

- `add` stores one combination.
- `duplicate` keeps the list unique.

## How to get to it (user POV)

Use `/smarttrades filter list` and `/smarttrades filter add minecraft:enchanted_book minecraft:mending`.

## Driving it with the Fabric server

Preconditions: Both players start without filters.

- **Add twice.** The batch checks an empty list, then results `1` and `0` for identical additions.
- **Read back.** List again for `1`. The other player still has no filters.

## Gotchas

The second player does not issue the list command. The server checks their stored list.
