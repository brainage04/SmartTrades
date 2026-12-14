# Toggle a plain book

A plain book filter can coexist with the Mending filter.

## Sub-features

- `invalid` rejects unknown IDs.
- `toggle` adds and removes a plain book.

## How to get to it (user POV)

Use `/smarttrades filter toggle minecraft:book`.

## Driving it with the Fabric server

Preconditions: Keep the Mending filter.

- **Reject.** `/smarttrades filter add smarttrades:missing` and `/smarttrades filter add minecraft:book smarttrades:missing` return `0`. One entry remains.
- **Toggle twice.** Both calls return `1`. The server checks two stored entries after the first.

## Gotchas

The return value indicates a change, not the new count.
