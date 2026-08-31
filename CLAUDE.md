# Mixed Blessings (`mixedblessings`)

**Not Mine Legacy: Mixed Blessings** — a Minecraft 1.20.1 Forge module. Temog-pack-specific
**status effects** and **enchantments**: the blessings and the afflictions alike.

Split out of the `temog-port` monorepo (`modern_1.20.1`) at commit `1cedd534`. This repo is one
of nine independent repos in the Not Mine Legacy family; the monorepo is now a read-only backup.

---

## Identity — what lives here

| Area | Contents |
|---|---|
| **Masquerade** (SE-01) | Server-side mob **target scrambling** + a client-side **model-swap illusion** (entities render as each other), with variant/gear/pose projection, "Signal Corruption" glitch FX, and reveal-on-touch/hit |
| **Vertigo** (SE-02) | Camera sway + movement drag for players, stagger for mobs |
| **Heightened Senses** | Post-process blur shader + through-wall sensing |
| **Immobilized** | Movement-lock effect (used by Remnant Stars' Elder Guardian beam), applied via `mixin/common/Immobilized*` |
| **Masquerade Aspect** | Weapon enchantment that applies Masquerade on hit |
| Potions + brewing | Full potion families (base + `long_*`), splash/lingering/tipped arrow, `BrewingRecipeRegistry` wiring |
| Particles | `masquerade_swirl`, `vertigo_swirl`, `glitch_fleck`, `glitch_bar` |

**Deliberately NOT here** — Blight-tied content stays in **Remnant Stars**: the Blight effect,
the Flashguard shield enchantment, and ritual-only Lunar Restoration.

Entry point: `src/main/java/com/temog/notminelegacy/mixedblessings/MixedBlessings.java`.
Registries are `DeferredRegister`s under `registry/`, all wired from the constructor.

---

## Dependencies

| Mod | Kind | How it is consumed |
|---|---|---|
| **`notminelegacy`** (NML core) | **MANDATORY** (`mods.toml`, `mandatory=true`, `ordering=AFTER`) | `compileOnly fg.deobf('local.runmods:notminelegacy:1.0.0')` — from a **jar**, never by copying NML source |
| **`buildingbridges`** | **OPTIONAL**, client-side only | `compileOnly fg.deobf('local.runmods:buildingbridges:1.0.0')`; guarded at runtime (see below) |
| **`citadel`** | **OPTIONAL**, client-side only | **Reflection-only — no compile import, no `compileOnly` line.** Runtime-staged in `run/mods_raw/` so dev runs can exercise it |

### The BuildingBridges classload-isolation contract (load-bearing)

`MasqueradeVariantProjector` caches `ModList.get().isLoaded("buildingbridges")` into a `boolean`
at class-load and, only when true, calls **`compat/BuildingBridgesVariantCompat`** — which is the
*sole* holder of the hard `com.temog.notminelegacy.buildingbridges.*` import.

**The gate check and the import must stay in different classes.** Java resolves classes lazily,
so the import alone is harmless; but the JVM loads *and verifies* `BuildingBridgesVariantCompat`
the moment any caller references it, and verifying a class that hard-references absent
`buildingbridges` types throws `NoClassDefFoundError`. Keeping them separate guarantees the compat
class is **never loaded at all** without BuildingBridges — not merely "never does anything
harmful". Do not inline the compat call into the projector, and do not add a second
`buildingbridges` import anywhere outside `compat/`.

Citadel follows the same shape but via guarded, cached **reflection** in
`MasqueradeAnimationProjector` (`CitadelAnimationResetter` pins `IAnimatedEntity` standins to
`NO_ANIMATION`) — hence no compile jar at all.

### Module-ownership etiquette

- **Never copy NML (or any sibling) source into this repo.** Siblings are consumed as built jars.
- This module may depend on `notminelegacy` (mandatory) and `buildingbridges` (optional, guarded).
  It must not acquire dependencies on other NML modules without orchestrator sign-off.
- Enchantment/effect compat belongs here or in Overdue Overhauls; **cross-mod bridges belong in
  Building Bridges**. MixedBlessings and BuildingBridges must never become mutually importing —
  the MB→BB direction is one-way and optional.

---

## Build and run

Requires **JDK 17**. Gradle daemon is disabled (`gradle.properties`); ForgeGradle is pinned to
**6.0.54**, Minecraft **1.20.1**, Forge **47.4.10**, mappings `official` 1.20.1.

```powershell
# 0. Stage local dependency jars FIRST — see DEV_JARS.md for sources and SHA-256s.
#    run/ is gitignored, so a fresh clone starts with an empty run/mods_raw.
.\gradlew.bat stageRunMods --offline

# 1. Compile / build (offline first; drop --offline only if Gradle reports an uncached artifact)
.\gradlew.bat compileJava --offline
.\gradlew.bat build --offline        # -> build/libs/mixedblessings-1.0.0.jar

# 2. Dev runs
.\gradlew.bat runClient --offline
.\gradlew.bat runServer --offline
.\gradlew.bat runClient --dry-run --offline   # configuration-only proof, launches nothing
```

`stageRunMods` builds a small local Maven repo from `run/mods_raw/*.jar`. **The filename there is
load-bearing**: a sibling must be named exactly `<modid>-1.0.0.jar` or the parsed coordinate
`local.runmods:<modid>:1.0.0` stops resolving.

### Gotchas that have each cost a real failure

- `settings.gradle` is not optional — without it Gradle names the project after the directory and
  `pluginManagement` loses the MinecraftForge repository.
- This repo ships **exactly one** mixin config, `mixedblessings.mixins.json`. It is passed as
  `-mixin.config=` in `build.gradle` **and** declared in `mods.toml`. A config registered in
  `mods.toml` but missing from the run args silently never loads in dev — no error, no log line.
- `run/` is gitignored, which is why `log4j2.xml` lives at tracked **`config/log4j2.xml`** and the
  jvmArg points at that absolute path.
- `Cannot deobfuscate dependency of type DefaultFileCollectionDependency` on `fg.deobf(files(...))`
  is an expected warning, present in the monorepo too. Not an error.
- The processed `META-INF/mods.toml` and `pack.mcmeta` must contain **no `${` token** after
  `processResources`.

---

## Pointers

- **`../../_context/`** — shared migration context: `LEADER_PROTOCOL.md`, `rules/path-scoped/`
  (canonical copies of the rules mirrored into `.claude/rules/` here), `memory/`, `skills/`.
- **`../../_reference/mixed-blessing/`** — this module's reference docs
  (`docs/HEIGHTENED_SENSES_PLAN.md`). Read-only during feature work.
- **`../../_reference/upstream/`, `../../_reference/legacy/`** — third-party and legacy sources,
  reference only; never vendored into this repo.
- **`../../_tools/built-jars/`, `../../_tools/seed-jars/`** — sibling jars to stage into
  `run/mods_raw/`. Prefer `built-jars`; fall back to `seed-jars` and record which was used.
- **`DEV_JARS.md`** — the exact jars this repo needs, their sources, and SHA-256s.

### Local rules (`.claude/rules/`)

- **`masquerade-vertigo-effects.md`** — the full Masquerade/Vertigo architecture: effect+potion+
  particle stack, the dispatcher-level render swap, animation/variant/gear projection, pose
  grafting, glitch FX, reveal-on-touch, and the target-scramble pitfalls. **Read this before
  touching anything under `client/masquerade/` or `mixin/client/`.**
- **`enchantment-armor-compat.md`** — run the horse-barding / wolf-armor compatibility scan
  **before** designing, registering, or re-categorising any enchantment.
