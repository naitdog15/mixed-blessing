# Dev Jars — mixed-blessing

These jars are gitignored local dependencies (`run/` is in `.gitignore`). Copy them into
`run/mods_raw/` **before** building — `stageRunMods` turns that directory into a small local Maven
repo, and `compileJava` resolves `local.runmods:*` coordinates out of it.

**The filename is load-bearing.** A sibling jar must be named exactly `<modid>-1.0.0.jar`; the
coordinate is parsed from the filename, so renaming it breaks
`compileOnly fg.deobf('local.runmods:<modid>:1.0.0')` with
`Error getting artifact: local.runmods:<modid>:1.0.0_mapped_official_1.20.1:null@pom`.

| Filename | Scope | Source location | SHA-256 |
|---|---|---|---|
| `notminelegacy-1.0.0.jar` | compile (mandatory dependency) | `../../_tools/built-jars/` (sibling, **freshly built**) | `55b112e5f56132e82847bff0804365901d9dff10bc7c89e3688beb871426a6ea` |
| `buildingbridges-1.0.0.jar` | compile (guarded optional — `MB→BB`) | `../../_tools/seed-jars/` (**seed bootstrap** — see note) | `6ca989d00c0ee3f436bce43eac3d6d7ef321a137b4da642104d58a0ca9b24610` |
| `citadel-2.6.3-1.20.1.jar` | runtime, optional (reflection-only — **no compile import**) | original workspace `modern_1.20.1/run/mods_raw/` (read-only) | `56c7ab87348a5292583aac787b6cf11b5193e77f02af1d17ea75a96f8640b3ce` |

## Notes

**`buildingbridges` is a SEED-JAR BOOTSTRAP.** At the time this repo was built, `building-bridges`
had not yet been rebuilt into `../../_tools/built-jars/`, so its jar came from
`../../_tools/seed-jars/` — the golden monorepo-built artifact at `@1cedd534`. This is the
sanctioned fallback (LEADER_PROTOCOL §3) and is what breaks the module build-order cycles. When a
freshly built `buildingbridges-1.0.0.jar` lands in `_tools/built-jars/`, re-stage from there and
update the hash above.

**Citadel gets no `compileOnly` line.** All Citadel access in this module is *reflective*
(`MasqueradeAnimationProjector`'s `CitadelAnimationResetter` pins `IAnimatedEntity` standins to
`NO_ANIMATION` behind `ModList.get().isLoaded("citadel")`), so there is no compile-time import to
satisfy. It is staged in `run/mods_raw/` for **runtime only**, so a dev run can actually exercise
that path. Do not add it to `dependencies { }` — this module has no third-party compile jars at all.

**No other third-party jars are required.** `mods.toml` declares only `forge`, `minecraft` and
`notminelegacy` as `mandatory=true`; `buildingbridges` and `citadel` are both
`mandatory=false, side="CLIENT"`.

## Staging

```powershell
$R   = '..\..'          # temog-port- root, relative to this repo
New-Item -ItemType Directory -Force -Path 'run\mods_raw' | Out-Null
robocopy "$R\_tools\built-jars" 'run\mods_raw' 'notminelegacy-1.0.0.jar'   /NJH /NJS /NP
robocopy "$R\_tools\seed-jars"  'run\mods_raw' 'buildingbridges-1.0.0.jar' /NJH /NJS /NP
robocopy 'C:\Users\Nathan\Documents\Minecraft\Temog3Workspace\temog-port\modern_1.20.1\run\mods_raw' `
         'run\mods_raw' 'citadel-2.6.3-1.20.1.jar' /NJH /NJS /NP
.\gradlew.bat stageRunMods --offline
```

`run/eula.txt` (`eula=true`) is copied from the monorepo's `modern_1.20.1/run/eula.txt` so
`runServer` can start. Robocopy exit codes 0–7 are success; never use `/MOV`, `/MOVE` or `/MIR`.
