# Test results (what was actually run)

All tests ran in a sandbox **without Minecraft**. Minecraft/Fabric classes were replaced by small stand-ins, so these
tests prove my own logic, not the integration with the game.

| Test | Result |
|---|---|
| Type-check of all sources against API stand-ins, `-Xlint:all` | 0 errors, 0 warnings |
| Logic tests, part 1 (amount parsing, profit maths, wheel pointer vs drawn slice over 20 000 spins, raffle reel) | 21 / 21 passed |
| Logic tests, part 2 (payments, spoofing, giveaway, !join, duplicates, remove, multiple winners, custom join word, coinflip, poll, reaction, Pay Confirm chain, profiles, backup, reset, sky gate, username validation) | 52 / 52 passed |
| Payment formats documented by other DonutSMP mods (space after $, dotted names, "You were paid ... by", amount-only sales, action bar, spoof attempts, `/dhud line`) | 16 / 16 passed |
| Menu (39 checks): all 20 pages/sub-pages fit inside the panel without overlapping at three screen sizes; clicks through the normal Minecraft click route: sidebar, toggles, cycles, -/+ buttons, paging, colour swatches, games, Pay Confirm, Feature Lab, close; typing in the username box; Connect with an empty name shows an error, Disconnect works | 39 / 39 passed |
| TikTok manager with **real Node + npm**: extracts files, runs `npm install`, starts the bridge, reports status, disconnects (run on an earlier build; this code did not change) | passed. The sandbox cannot reach TikTok, so it correctly reported "could not connect" and **never** "Connected" |
| TikTok manager with Node.js missing | passed: clear "Node.js not found" error |
| 15 sky presets rendered to pictures | look as intended; at most 399 draw calls per frame |
| Menu pages rendered to pictures | layout checked by eye |
| Resource pack textures | generated from the official 26.3 textures, checked visually |

## NOT tested
Real compile against Minecraft 26.3 (happens on GitHub), starting the game, opening the menu with the backslash key,
Dutch keyboard layout, clicking and typing in the real game, a real TikTok LIVE connection, gift/follow events, resource
pack loading, real payments on DonutSMP, frame rate and memory.
