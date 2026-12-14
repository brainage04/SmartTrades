---
name: verify-smarttrades
description: Verify SmartTrades filter commands, player isolation and removal on the Fabric server.
---

# Verify SmartTrades

## Doctor
Use a fresh checkout. Read `skill://verify-smarttrades/features/README.md`. Require both the wrapper check and a ready node that fits the 12G GameTest gate. Repeat after any failure.
```bash
lib=/srv/agent-ssd1/verify-siblings/brainagelib-2.0.0/BrainageLib
test -x "$lib/gradlew" && test -x ./gradlew && test ! -e filter.xml && nomad-heavy --status
```
## Launch
```bash
proof=~/agent-work/SmartTrades/verify/filter/$(date +%s)
mkdir -p "$proof"
nomad-heavy --mem 12G --checkout "$PWD" --sibling "$lib" --cleanup -- bash -ec '
  (cd ../BrainageLib && ./gradlew --no-daemon --console=plain -q publishAllPublicationsToLocalRepository)
  JAVA_TOOL_OPTIONS="-Dfabric-api.gametest.report-file=$PWD/filter.xml" ./gradlew --no-daemon --console=plain :fabric:runProductionServerGameTest
  grep -i filter filter.xml
' > "$proof/filter.log" 2>&1
```
## Drive
Wait for `Started game test server`. The Fabric batch runs the player commands in `SmartTradesGameTests.java:459-516` through the server dispatcher at lines 1051-1063. Follow the map in order on the same server.
## Evidence
Require exit zero, `required tests passed`, `BUILD SUCCESSFUL` and the XML testcase `smarttrades-gametest:smart_trades_game_test_filter_commands_validate_and_isolate_players`. Check the case for success, not just its name. Keep the log with the command sequence and result checks in the map.
## Cleanup
Wait for `Game test server shutting down`. Nomad cleans the mirror. Discard only the disposable checkout. Reopen `"$proof/filter.log"` and check the XML again.
