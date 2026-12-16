# Pillager’s Gun and Musket Mod compatibility

Install the same gun mods and dependencies on the server and each client. You can use either integration by itself or install both. Neither requires TaCZ or a companion datapack.

**Fully managed** means Villager Guard Gunners can apply Guard Orders, use carried supplies, reload and protect allies with the listed items. The tables describe guards under its control. A guard showing **External Control** follows the other mod’s behavior for the affected actions.

## Forge 1.20.1

Tested on Forge 47.4.10 with Java 17 and Guard Villagers 1.6.20.

| Tested mod | Support | Installation and settings |
| --- | --- | --- |
| [Pillager’s Gun 4.0.1](https://www.curseforge.com/minecraft/mc-mods/pillagers-gun/files/9577220) | Fully managed for the four ordinary guns | If TaCZ is installed, Pillager’s Gun requires TaCZ 1.2.0 or newer. Earlier TaCZ builds are blocked by that dependency. |
| [Musket Mod 1.5.4](https://modrinth.com/mod/musket-mod/version/TMhHD4WK) | Fully managed for all five guns | Install Cloth Config API for Forge. Tested with 11.1.165. |

In `PillagersGun-common.toml`, **Villager Spawn With Gun** and **Villager Armed Chance** control the external roll. **Villager Spawn With TACZ Gun** is separate. These settings also affect recruits. Use the Villager Guard Gunners preference below to change guard behavior independently.

Pack authors who customize `forge:born_with_gun` and `forge:pillager_gunner` should keep guard eligibility consistent. The first tag affects equipment and the second affects behavior. An external assignment alone can leave an item equipped without a controller.

## NeoForge 1.21.1

Tested on NeoForge 21.1.233 and 21.1.249 with Java 21 and Guard Villagers 2.4.13. Install only one Pillager’s Gun port. The two builds share a mod ID and handle guards differently.

| Tested mod | Support | Installation and settings |
| --- | --- | --- |
| [Pillager’s Gun 3.2.2](https://www.curseforge.com/minecraft/mc-mods/pillagers-gun-unofficial-port/files/8799636) | Fully managed for the four ordinary guns | Requires NeoForge 21.1.249 or newer 21.1.x. The external roll uses `allowedGunMobs`, `enableGuardGuns` and `guardEquipChance` in `pillagers_gun.json`. Adding this port leaves saved guards’ equipment intact. |
| [Pillager’s Gun 3.3.4](https://www.curseforge.com/minecraft/mc-mods/pillagers-gun-unofficial-port/files/8159548) | Fully managed for the four ordinary guns | Tested on 21.1.233 and 21.1.249. This port equips pillagers. Villager Guard Gunners handles guard equipment directly. |
| [Musket Mod 1.5.4](https://modrinth.com/mod/musket-mod/version/hro6S6DK) | Fully managed for all five guns | Install Cloth Config API 15 or newer for NeoForge. Tested with 15.0.166. |

## Supported equipment

| Mod | Guard items | Supplies |
| --- | --- | --- |
| Pillager’s Gun | Pistol, shotgun, assault rifle and sniper rifle | Each takes its own refill item. One refill supplies one magazine. The sniper rifle uses the registry path `snipers_rifle`. |
| Musket Mod | Pistol, musket, scoped musket, musket with bayonet and blunderbuss | All take cartridges. The bayonet variant uses the same ranged behavior as the basic musket. |

Pillager’s Gun bazookas, rockets, flamethrowers and other special items are outside the supported list. An external mod can still equip them. Changing the controller does not replace an existing guard’s gear.

Use the guard’s ammo slots, Village Armories or [Quartermaster service](quartermaster-service.md) for supplies. [Quartermaster trades](quartermaster-trades.md) include refills and cartridges. Optional gun sales add an unloaded Musket Mod pistol and musket. Both virtual infinite ammo settings apply to managed guards. Creative boxes are specific to TaCZ.

## Choosing who equips guards

Open **Compatibility → Pillager’s Gun** in Fzzy Config on the server. Restart after changing the setting. It applies where Pillager’s Gun also handles guards.

| Selection | Result |
| --- | --- |
| Automatic | Pillager’s Gun keeps its equipment roll when enabled, even at zero chance. That roll can exceed the nearby cap. Villager Guard Gunners manages supported items when it can take exclusive control. |
| Villager Guard Gunners | Choose this for the configured spawn sources, probabilities, nearby cap and [loadout pools](natural-guard-loadouts.md). If control is unavailable, the guard skips the competing assignment. |
| External Mod | Pillager’s Gun handles combat and supplies for its own guns. Hold Fire still applies to its supported guard actions. Movement can differ from Guard Orders. Villager Guard Gunners still manages Musket Mod guns and, on Forge, TaCZ guns. |

Turning off **Combat and Village AI** stops Villager Guard Gunners from managing combat. If your version of Pillager’s Gun has its own guard behavior, it can still handle its guns, even when you selected **Villager Guard Gunners**. This does not give guards another equipment roll.

When Villager Guard Gunners issues a guard a gun from Pillager’s Gun, the guard does not drop it on death. Refills and player replacements follow the normal drop settings.

Use `/vgg inspect` on a guard to check who handles equipment, combat and supplies. A zero chance and a disabled equipment setting have different effects. A missed external roll never gives a guard a second chance.

To use only Musket Mod equipment for a difficulty, select `villagerguardgunners:village_militia`. When using a guard-aware Pillager’s Gun build, choose **Villager Guard Gunners** for that pool to control new guards.

## Changing a modpack

Other builds are unverified. The loader can accept a newer version while the integration skips unrecognized classes or settings. Check the server log and inspect a guard before deploying a new combination.

Back up the world before removing a provider. Minecraft can discard missing items and report missing registry entries. Move valuable gear to safety and keep the backup until you have checked the updated world.
