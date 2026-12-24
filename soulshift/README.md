# Soulshift

**Kill it. Collect its soul. Become it.**

A shape shifting mod for Minecraft Java **26.4.1** (Fabric). Defeat a mob to collect its soul, open your Soul Book and turn into it, with its body, voice, strengths, weaknesses and special abilities. There are 91 forms.

![The Soul Book](docs/soul-book.png)

![A spider, a dragon, a creeper and a ghast, all of them players](docs/forms.png)

## How it works

| Key | What it does |
| --- | --- |
| `V` | Opens the Soul Book, where you pick a form |
| `Shift` + `V` | Quickly switches between human and your last form |
| `B` / `N` | First / second ability of your form |

All keys can be changed in the controls menu, under "Soulshift".

- **Souls.** The first kill of a mob unlocks its form. You look like the last one you defeated: kill a pink sheep, become a pink sheep. The charge of a charged creeper stays with you.
- **Mastery.** 5 kills raise a form to level II, 15 kills to level III. Each level gives more health, more damage and shorter cooldowns.
- **Every form has a price.** A zombie is strong and is healed by poison and harming, but healing potions hurt it, and it burns in the sun without a helmet. A blaze flies and burns whatever it hits, but water hurts. A cod is brilliant in water and helpless on land.
- **Mobs believe you.** Monsters leave monster forms alone until you attack them. Iron golems do not like that, wolves hunt skeletons and sheep, creepers run from cats, villagers run from zombies.
- **Soul Break.** When a form's health runs out, you do not die: the form shatters, and you are human again with three hearts. You cannot shift for the next 60 seconds.
- **Big forms need room.** You cannot become an iron golem in a two block high tunnel.

Mobs from other mods work too. They get a form made from their own health, damage, speed and size.

## Installing

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.4.1.
2. Put the [Fabric API](https://modrinth.com/mod/fabric-api) and `soulshift-1.0.0+26.4.1.jar` into the `mods` folder.

For multiplayer, the server and every player need both.

## Settings

`config/soulshift.json` is created on the first start. The server's file counts.

| Setting | Default | Meaning |
| --- | --- | --- |
| `soulBreak` | `true` | Forms shatter instead of you dying |
| `soulBreakCooldownSeconds` | `60` | How long you stay human after that |
| `shiftCooldownSeconds` | `3` | Pause between two shifts |
| `sunburn` | `true` | Undead forms burn in the sun |
| `mobsRespectForms` | `true` | Mobs react to your form |
| `flightCostsFood` | `true` | Flying makes hungry |
| `abilitiesBreakBlocks` | `true` | Creeper blasts and the like break blocks (only if the `mobGriefing` game rule allows it too) |

## Commands (operators)

```
/soulshift unlock <player> <form|all> [kills]
/soulshift shift <player> <form>
/soulshift human <player>
/soulshift reset <player>
```

## Building

Needs JDK 25.

```
./gradlew assemble          # the mod: build/libs/soulshift-1.0.0+26.4.1.jar
./gradlew runClient         # try it
./gradlew runGameTest       # rules, tested on a real server
./gradlew runClientGameTest # looks, tested in a real client, with screenshots
```

The sounds and the icon are generated: `python3 tools/make_sounds.py`, `python3 tools/make_icon.py`. How the mod is built is described in [DESIGN.md](DESIGN.md).
