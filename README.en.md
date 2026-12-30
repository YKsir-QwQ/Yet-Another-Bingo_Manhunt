<p align="center"><img src="src/main/resources/assets/bingo_manhunt/icon.png" width="96" alt="Manhunt"></p>

# Yet Another Bingo: Manhunt

[简体中文](README.md) · [Download the Fabric pack for Minecraft 26.4.1](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack) · [Other versions](docs/VERSIONS.md) · [Standalone mods](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)

[![Manhunt gameplay trailer, 40 seconds, MP4](docs/media/manhunt.jpg)](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt-Trailer-1.4.0.mp4)

The prey need one more tile in the top row. As a hunter, you can chase them with your compass or finish the top-right tile on your own card to block theirs. **The position matters, even when the tasks differ.**

## Start a match

1. Import the pack into a launcher that supports Modrinth packs. Use Java 25 for Minecraft 26.x. All players need the same pack version.
2. Enter the **BINGO!** lobby and choose **Manhunt**. Hunters join on the left, prey on the right. You need at least one player on each side.
3. The host sets a time limit and starts the game. Press **Y** to view your team's 5×5 card. Hunters can see both cards. Prey can only see their own.
4. Hunters can right-click the compass in hotbar slot 9 to select a target. In the same dimension, the HUD shows distance and an arrow indicating whether the target is above or below you.

## How to win

**Prey** win by completing a row, column or diagonal before time runs out. The host can set a goal of 1–12 lines or 1–25 tasks per card and require multiple cards. Prey have one life each. Surviving teammates can still win.

**Hunters** win if all prey are eliminated or if time runs out before the prey meet their goal. Hunters normally respawn. In Hardcore, everyone has one life. Play continues if all hunters die. If both teams are eliminated together, the hunters win. Players who stay offline for 15 minutes of match time are eliminated by default.

| Hunters complete | What gets sealed on the prey card |
| --- | --- |
| One tile | The tile at the same position |
| A new line | The matching row, column or diagonal |
| All 25 tiles | The entire card. Hunters immediately get a fresh card and can keep playing. |

Sealed tiles cannot score or count toward a winning line. Existing progress counts again when the seal expires. Hover over a red tile to see its timer. Tile and line seals share a timer. Full-card seals have a separate timer. Both default to 10 minutes. Choose 5, 10, 15 or 20 minutes in the lobby, or set 1–3600 seconds in Mod Menu.

## Match options

- Set each side's difficulty, spawn dimension and starting items independently. Hunters normally start 200–400 blocks from the prey.
- Inventory mode requires your team to keep the items. Consume mode spends them when they score. Only one of these modes can be active. You can also hide tasks or periodically shuffle the card. Lockout is only available in regular Bingo.
- Prey never need to die to score. Hardcore also excludes challenges involving avoiding specific deaths for every team in both Bingo and Manhunt.
- The team chest submits eligible items automatically. Team teleport seals a random tile on your card for 10 minutes and starts a shared five-minute cooldown.
- After elimination, respawn to fly around the match world. The optional **Bingo Spectator** mod adds first-person following and a read-only inventory. Press **O** to choose a player.

## Commands

| Command | Purpose |
| --- | --- |
| `/manhunt lobby` | Open the lobby settings as host |
| `/manhunt join hunter` or `/manhunt join prey` | Choose your team before the match |
| `/manhunt difficulty hunter hard` | Change the difficulty and regenerate both cards. Substitute `prey` to change the other team. |
| `/manhunt disable` | Return to regular Bingo |
| `/manhunt test status` | Check the current rules as an operator |
| `/manhunt test seal line` | Preview a seal privately as an operator. Accepts `single`, `line` or `full`. |
| `/bingospectator watch Alex` | Follow Alex as a spectator with Bingo Spectator installed |

Difficulty levels are `easy`, `medium`, `hard`, `extreme` and `impossible`.

Built on [Yet Another Bingo](https://horrific.dev/bingo/) and [Ultimate](https://gitlab.com/horrific-tweaks/bingo-modpack). [Contributors and credits](CONTRIBUTORS.md) · [Vanilla Tweaks](https://vanillatweaks.net/)
