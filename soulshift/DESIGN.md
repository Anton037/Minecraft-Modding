# Soulshift: design

**Kill it. Collect its soul. Become it.**

## Goal
Every living mob in the game (also mobs from other mods) can be collected by killing it and then
worn as a body: its look, size, sounds, strengths, special ability, and also its weaknesses.
A form must never be just a costume: each one changes how you play, for better and for worse.

## The loop
1. **Kill** a mob: its soul flies to you and the form is unlocked, with the look (colour, breed, job) of the one you killed.
2. **V** opens the Soul Book: a grid of living 3D previews, search, favourites, and a page with stats, strengths, weaknesses and abilities.
3. **Shift**: burst of souls, body morphs, hitbox and eye height change, everybody sees the mob.
4. **B / N** use the form's abilities. **Shift+V** quickly returns to human or to the last form.
5. **Mastery**: kill more of the same mob (5 = II, 15 = III) for more health, more damage and shorter cooldowns.

## Rules
- Undead: Poison, Wither and Harming **heal**; Healing and Regeneration **hurt**. Many burn in the sun unless they wear a helmet.
- Bodies follow the game's own mob tags: what cannot drown, fall, freeze or be poisoned in the game cannot as a form either.
  The test `formsAreAsToughAsTheRealMobs` compares the whole catalog with the tags. Two deliberate differences: breezes do not drown
  (vanilla ones do, but wind has no lungs), and undead forms are never immune to Poison or Wither, because both heal them.
- Transformations (`Change`, `Metamorphosis`): water and powder snow take as long as for the real mobs, and leaving stops them. Lightning
  works at once. Piglins and hoglins would zombify within 15 seconds outside the Nether, which would make them useless, so for them it happens
  at a deadly blow instead of a Soul Break. A transformation unlocks the new soul.
- Mob reactions: monsters ignore a monster or animal form until you hit them. Golems hunt monster forms, wolves hunt
  sheep and skeleton forms, foxes hunt chicken forms, villagers run from zombie and illager forms, creepers run from cats, skeletons from wolves, spiders from armadillos.
- Soul Break: dying in a form does not kill you. The form shatters, you are human again with 6 health, and shifting is locked for 60 s.
  Void and /kill still kill.
- A form needs room: you cannot shift into something that does not fit where you stand.
- Forms are kept on death. The active form is dropped on death.
- Unknown (modded) mobs get stats and traits derived from their own attributes and tags.

## Approaches considered
- *Data pack JSON per form*: editable by players, but abilities still need code and every trait needs a schema. Rejected for v1.
- *Swap the player model only*: simple, but no real hitbox, sounds or behaviour. Rejected.
- **Chosen:** a hidden "body" mob of the real type per shifted player (never added to the world). It supplies size, sounds,
  and rendering through the game's own renderer, so animations and other mods' mobs work without special cases. Stats, traits
  and abilities come from one Java catalog.

## Structure
- `form/` what a form is (`Form`, `Trait`, `Ability`, `Forms`), and `FormCatalog` with the actual content
- `ability/` implementations of the abilities
- `data/` what is saved and synced (`SoulBook`, `ShapeState`, `Timers`)
- `world/` rules running on the server (`ShapeManager`, `TraitTicker`, `Metamorphosis`, `Relations`, `Tasks`)
- `client/` rendering, Soul Book, guide and settings screens, HUD, toasts
