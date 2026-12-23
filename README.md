# CraftCases

CraftCases is a standalone cases plugin with roulette animation for Paper/Spigot 1.20.x (Java 17+).

## Build
```bash
bash build.sh
```
Output: `build/CraftCases-1.0.0.jar`

## Install
1. Copy `build/CraftCases-1.0.0.jar` into the server `plugins/` folder.
2. Start the server. Default config is generated in `plugins/CraftCases/config.yml`.
3. Edit cases and rewards, then run `/cases reload`.

## Config notes
- Keys are virtual: each player has a key balance per case, stored in `plugins/CraftCases/keys.yml`
  (not in the inventory). A player needs a key to open a case by LMB in the menu. One key is
  taken when the roulette starts, and returned if the roulette is cancelled. The menu shows
  the player's key count for each case.
- `cases.<id>.rewards` is a list. Each reward has `id`, `display`, `name`, `weight`,
  `commands` (run by console, `%player%` is replaced), optional `lore` and `broadcast`.
- Custom items from the game: hold the item and run `/cases add <case> [weight]` (admin),
  or open the visual editor `/cases edit <case>` and put an item from your inventory into an
  empty slot of the editor (it is added with weight 10).
  The item is saved to config as `item-data` (Base64), shown in the menu/roulette as is,
  and given to the player directly on win.
- The chance is calculated from `weight`: `weight / totalWeight * 100`.
- `settings.roulette-title` sets the title of the roulette screen.

## Commands
- `/cases` — open cases menu. LMB on a case starts the roulette (needs a key), RMB shows
  rewards and chances.
- `/cases give <player> <case> [amount]` — admin, add case keys to a player's balance (default 1)
- `/cases giveall <case> [amount]` — admin, add case keys to all online players (default 1)
- `/cases list` — list cases
- `/cases reload` — admin
- `/cases add <case> [weight]` — admin, add the item in your hand to a case as a reward (default weight 10)
- `/cases edit <case>` — admin, visual editor of a case: LMB on a reward = weight +5,
  RMB = weight -5, Shift+RMB = remove reward, put an item from your inventory into an empty
  slot of the editor = add it as a reward with weight 10

Permissions: `craftcases.use` (default true), `craftcases.admin` (default op).
