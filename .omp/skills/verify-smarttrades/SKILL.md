---
name: verify-smarttrades
description: Verify SmartTrades filter commands, player isolation and removal on the Fabric server.
---

# Verify SmartTrades

## Doctor
Use a fresh checkout. Read `skill://verify-smarttrades/features/README.md`. Require both the wrapper check and a ready node that fits the 12G GameTest gate. Repeat after any failure.
```bash
lib=/srv/agent-ssd1/verify-siblings/brainagelib-3.3.0/BrainageLib
test -x "$lib/gradlew" && test -x ./gradlew && test ! -e filter.xml && nomad-heavy --status
```
## Launch
Use the same shell as Doctor so `$lib` names the checked sibling.
```bash
proof=~/agent-work/SmartTrades/verify/filter/$(date +%s)
mkdir -p "$proof"
nomad-heavy --mem 12G --checkout "$PWD" --sibling "$lib" --cleanup -- bash -ec '
  (cd ../BrainageLib && ./gradlew --no-daemon --console=plain -q publishAllPublicationsToLocalRepository)
  JAVA_TOOL_OPTIONS="-Dfabric-api.gametest.report-file=$PWD/filter.xml" ./gradlew --no-daemon --console=plain :fabric:runProductionServerGameTest
  cat filter.xml
' > "$proof/filter.log" 2>&1
```
## Drive
Wait for `Started game test server`. The Fabric batch runs the player commands in `SmartTradesGameTests.filterCommandsValidateAndIsolatePlayers` through the server dispatcher. Follow the map in order on the same server.
## Evidence
Require exit zero, `required tests passed`, `BUILD SUCCESSFUL` and a self-closing `<testcase .../>` for `smarttrades-gametest:fabric_server_game_tests_filter_commands_validate_and_isolate_players`. Keep the full XML in the log beside the command sequence and result checks in the map.
## Cleanup
Wait for `Game test server shutting down`. Nomad cleans the mirror. Discard only the disposable checkout. Reopen `"$proof/filter.log"` and check the XML again.
