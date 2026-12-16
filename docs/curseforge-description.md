# Villager Guard Gunners

> **Pillager’s Gun and Musket Mod support** is built in. You can use either mod or both without a datapack.

Villager Guard Gunners is an add-on for **Guard Villagers** on **Forge 1.20.1** and **NeoForge 1.21.1**. Equip guards with guns and ammo, set patrol routes and organize squads. Guards can restock at Village Armories and get help from medics. Guard Orders and village services work without a gun mod.

I started developing this mod because powerful mobs in my modpack were wiping out villages. I wanted to give the guards a way to defend them without making the guards too powerful.

## Features

* **Guns and combat.** Guards aim, reload, avoid firing through protected allies and withdraw when they need help or ammo. You can adjust accuracy against players and mobs separately. Guard explosions preserve blocks by default.
* **Ammo and backup sidearms.** Each guard has three ammo slots and can carry a backup pistol, pick up dropped ammo and share spare supplies.
* **Guard Orders and squads.** Set engagement rules, tactics, movement, firing range and explosive permissions. Copy behavior with an Orders Ledger. Use a Squad Command Ledger to organize squads, set patrol routes and issue commands.
* **Village Armories.** Stock ammo for nearby guards. Armories support hoppers, pipes, comparators and squad restrictions.
* **Quartermasters.** Let an unemployed adult villager claim a stocked station. Enrolled guards can restock or maintain a loadout during work hours. Check shortages and manage guards through the overview. Quartermasters sell supplies, including refill items and cartridges. Gun sales start disabled.
* **Medical care.** Stock medical pouches and enable Medic Duty or Medical Retreat. With the optional casualty settings, medics can stabilize and revive downed guards or carry them to Recovery Cots.
* **Village defense.** Scale initial staffing with village size and enable automatic patrols. Village Watchtowers and garrisons provide additional positions. Initial staffing and garrisons do not replace killed guards.
* **Natural gun loadouts.** Newly spawned guards can receive guns and matching ammo based on difficulty, including Peaceful. Server settings and datapacks control the available loadouts, spawn sources, chances and nearby limits.

## Getting Started

1. Install Villager Guard Gunners and the required mods below on the server and each client. Install the same optional gun mods and their dependencies on both sides.
2. Create a guard through Guard Villagers. Open its inventory, put a supported gun in its main hand and add matching ammo.
3. Adjust Guard Orders, add a sidearm or assign a squad. For automatic supplies, stock a Village Armory or enroll the guard at a staffed Quartermaster station.

## Equipping New Guards

The regular Easy, Normal and Hard loadouts can use Pillager’s Gun and Musket Mod when none of the original choices are available. To equip new guards with Musket Mod guns, select `villagerguardgunners:village_militia` for the difficulty you play.

When Pillager’s Gun also equips guards, **Automatic** respects its equipment chance, including zero. To use your own loadout pools, spawn chances and nearby cap, choose **Villager Guard Gunners** under **Compatibility → Pillager’s Gun** in Fzzy Config and restart the server. **External Control** means Pillager’s Gun handles combat and supplies. Hold Fire still applies to supported actions. Movement can differ from Guard Orders.

## Optional Village Buildings Datapack

The [companion Village Buildings datapack](https://www.curseforge.com/minecraft/data-packs/villager-guard-gunners-village-buildings) includes **Barracks, Village Armories, Sentry Posts, Village Watchtowers, and Training Yards** in one universal ZIP.

The pack supports vanilla villages and selected regions from ChoiceTheorem’s Overhauled Village, Moog’s Missing Villages, Tidal Towns and Sky Villages. Missing village mods are skipped.

Place the ZIP for your Minecraft version in the world’s `datapacks` folder, enable Village Defense Building generation in Fzzy Config and restart. Explore new villages to find the buildings. Existing villages stay unchanged. Only the server needs the pack.

## Infinite Ammo

In Fzzy Config, open **Ammo Quality of Life → Infinite Ammo**. Choose **Off** for normal ammo use, or give managed guards unlimited reserves with or without reloading. Both virtual modes leave carried ammo untouched.

**Infinite Ammo with Creative Ammo Box** gives new TaCZ loadouts compatible creative boxes. Give boxes to existing guards manually. Other gun mods use regular supplies. Changing this setting leaves existing boxes and spawn chances unchanged.

## Requirements

| Component        | Minecraft 1.20.1 — Forge                 | Minecraft 1.21.1 — NeoForge                     |
| ---------------- | ---------------------------------------- | ----------------------------------------------- |
| Loader           | Forge 47.4.10 or newer 47.x              | NeoForge 21.1.233 or newer 21.1.x               |
| Java             | 17                                       | 21                                              |
| Guard Villagers | 1.6.19 or newer for Minecraft 1.20.1 | 2.4.12 or newer for Minecraft 1.21.1 |
| TaCZ (optional) | Official Forge release, 1.1.8 or newer for 1.20.1 | Official NeoForge release, 1.2.0 or newer, including hotfixes. |
| Fzzy Config      | 0.7.6 or newer 0.7.x for 1.20.1                | 0.7.7+1.21+neoforge or 0.7.7+fix1+1.21+neoforge |
| Kotlin for Forge | 4.12.0 (tested)                          | 5.12.0                                          |

Gun mods are optional. Back up your world before removing one, since Minecraft can discard its items.

*   **[Timeless and Classics Zero (TaCZ)](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-zero).** Use the official release for your loader. On NeoForge, older packs can need `/tacz convert universal` to generate 1.21.1 overlays.

*   **Pillager’s Gun.** Use the pistol, shotgun, assault rifle or sniper rifle with its matching refill. [Forge 4.0.1](https://www.curseforge.com/minecraft/mc-mods/pillagers-gun) requires TaCZ 1.2.0 or newer if you install both. Choose one [NeoForge port](https://www.curseforge.com/minecraft/mc-mods/pillagers-gun-unofficial-port). Version 3.2.2 requires NeoForge 21.1.249 or newer. Version 3.3.4 leaves guard equipment to Villager Guard Gunners.
*   **[Musket Mod](https://modrinth.com/mod/musket-mod).** Use version 1.5.4 with Cloth Config API. The pistol, musket, scoped musket, bayonet musket and blunderbuss all use cartridges.
*   **[MrCrayfish’s Gun Mod (Unofficial)](https://www.curseforge.com/minecraft/mc-mods/mrcrayfishs-gun-mod-unofficial).** Install Framework alongside it. On Minecraft 1.21.1, version 1.4.21 of the gun mod requires NeoForge 21.1.249 or newer and Framework 0.13.11 or newer.
*   **Point Blank.** Install GeckoLib and either [Vic’s Point Blank](https://www.curseforge.com/minecraft/mc-mods/vics-point-blank) or [Point Blank: Jelly](https://www.curseforge.com/minecraft/mc-mods/pointblank-jelly). Guards use hitscan guns and hold fire with projectile and explosive weapons.

## Servers, Modpacks, and Support

Downed guards, cot care and transport, size-based initial staffing, automatic village patrols, and Village Defense Building generation start disabled. Enable the features you want through Fzzy Config. Individual guards start with Medic Duty and Medical Retreat off.

Datapacks can customize gun loadouts, guard roles, treatment supplies, Quartermaster equipment and trades, ally protection, and village buildings. Operators can use `/vgg` commands to inspect guards and village systems.

Report issues with your Minecraft, loader, and mod versions, relevant logs, gun-pack list, and reproduction steps.

Villager Guard Gunners is an unofficial add-on and is not affiliated with or endorsed by the Guard Villagers or TaCZ development teams.
