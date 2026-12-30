<p align="center">
  <img src="src/main/resources/assets/bingo_spectator/icon.png" width="96" alt="Bingo Spectator">
</p>

<h1 align="center">Bingo Spectator</h1>

<p align="center">
  A standalone Fabric mod · <a href="README.md">简体中文</a> · <a href="../README.en.md">Manhunt</a>
</p>

**Press O to choose a player.** Fly over to them or watch through their eyes. While following someone, you can see their hands, health and hotbar, or inspect their inventory without taking anything. The host chooses the camera rules. Each spectator controls what appears on their own screen.

## Install

The [Manhunt packs](../docs/VERSIONS.md) include Bingo Spectator. You can also use it in a world without Bingo or Manhunt. Install Java 25, Fabric Loader and Fabric API, then put one matching JAR in the `mods` folder on both the server and every client. Remove any earlier copy of Bingo Spectator.

| Minecraft | Fabric Loader | Fabric API | Download Bingo Spectator 1.1.1 |
| --- | --- | --- | --- |
| 26.4 / 26.4.1 | 0.20.1 | 0.169.4+26.4 / 0.170.1+26.4.1 | [26.4 / 26.4.1](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.4.1.jar) |
| 26.3 | 0.20.1 | 0.167.0+26.3 | [26.3](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.3.jar) |
| 26.2 | 0.19.3 | 0.157.0+26.2 | [26.2](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.2.jar) |
| 26.1.2 | 0.19.2 | 0.150.0+26.1.2 | [26.1.2](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.1.2.jar) |

The JAR marked `mc26.4.1` works on both 26.4 and 26.4.1. Pick the Fabric API build for your exact Minecraft version.

## Watch a player

1. Respawn after elimination in Manhunt. In an ordinary world, an operator can run `/gamemode spectator Steve` to let Steve watch.
2. Press **O** and select an online player. Press **O** again to switch targets.
3. To inspect a player's inventory, follow them in **Attached** or **Hybrid** mode. Click **First person** until you see **Show all**, then select **View backpack** or press your inventory key (**E** by default).

Manhunt also supports free flight after elimination without Bingo Spectator. During a match, you can follow living teammates. If your last teammate disconnects, the list can stay empty until they rejoin or the offline timer expires. Once your team is out, surviving players on other teams become available. These rules apply to the menu and the watch command.

## Camera and display settings

Open **Mod Menu → Bingo Spectator** or **More features → Team & tools → Spectating** in the Manhunt lobby. Hosts and operators can change the server mode. In the main menu, the same setting defines the default for your next local world.

| Mode | What happens when you select someone |
| --- | --- |
| Free flight (default) | Move behind the player and fly freely. |
| Attached | Follow a player in first person. You can switch players, but cannot detach. If nobody is available, wait for someone to return or respawn. |
| Hybrid | Follow a player in first person. Sneak or choose **Detach** to fly freely again. |

You can change **First-person display** even when the server mode is read-only. **Clear view** hides hands and HUD. **Hands only** shows held items. **Hands + HUD** adds the hotbar, health, hunger, armor, experience and air. **Show all** also enables the read-only backpack.

## Commands

| Command | Who can use it | Action |
| --- | --- | --- |
| `/bingospectator` or `/bingospectator status` | Anyone | Show the current server mode in your game language. |
| `/bingospectator mode normal` | Operator | Enable free flight. |
| `/bingospectator mode attached` | Operator | Lock spectators to a player's view. |
| `/bingospectator mode hybrid` | Operator | Allow both following and free flight. |
| `/bingospectator watch Alex` | Spectator | Choose Alex if eligible. |
| `/bingospectator leave` | Spectator | Detach in Hybrid mode. |

The server stores `mode=normal`, `mode=attached` or `mode=hybrid` in `config/bingo-spectator.properties`. Menu and command changes apply immediately. Restart the server after editing the file manually. Personal display settings are in `config/bingo-spectator-client.json`. Reassign **O** under the spectator category in the game's key bindings.
