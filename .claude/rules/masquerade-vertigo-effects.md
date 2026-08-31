---
paths:
  - "src/main/java/com/temog/notminelegacy/mixedblessings/**"
---

### Status effect + potion + particle stack (Masquerade / Vertigo, mixedblessings)

Full template for a new effect with potion family and custom particles — SE-01 "Masquerade"
(mob target scramble + client model-swap illusion) and SE-02 "Vertigo" (camera sway + mob
stagger), all in `mixedblessings` (moved out of `remnantstars` 2026-07-16; only the Blight
effect + Flashguard (shield enchantment, renamed from Blightguard 2026-07-20) + Lunar
Restoration remain RS-side):

- **Potions**: `MixedBlessingsPotions` (`DeferredRegister<Potion>`); base + `long_*` variants share
  the same `Potion` name string so display names collapse. Splash/lingering/tipped-arrow +
  creative tab entries come free from the registry. Brewing in `MixedBlessingsBrewing` via Forge
  `BrewingRecipeRegistry` inside `FMLCommonSetupEvent.enqueueWork` — **use `StrictNBTIngredient`
  for potion inputs** (plain `Ingredient.of(ItemStack)` ignores NBT and matches every potion;
  `TABrewing` has that latent bug). Redstone-extension recipes must be registered per container
  item (potion/splash/lingering) — only container *conversion* is free.
- **Hidden vanilla swirls, custom particles instead**: register effect instances with
  `showParticles=false` (`new MobEffectInstance(eff, dur, amp, false, false, true)`) and emit a
  custom `SimpleParticleType` server-side from a `LivingTickEvent` handler (`sendParticles`) —
  reaches all clients with no networking, unlike vanilla per-effect particles.
- **Masquerade render swap** (`mixin/client/MasqueradeDispatchSwapMixin` + `client/masquerade/
  MasqueradeClientState`): HEAD-cancellable `@Mixin(EntityRenderDispatcher)` on `render(...)`
  cancels the real entity's dispatch and re-dispatches an animation-projected standin through the
  same dispatcher. The standin is cached **per real entity id** (NOT per type — a shared-per-type
  dummy corrupts GeckoLib/`AnimationState` time accumulation across entities with differing
  `tickCount`, and defeats GeckoLib's per-object instance-cache isolation), created via
  `EntityType.create` for a mob partner or `RemotePlayer` with the partner's GameProfile. Every
  frame `MasqueradeAnimationProjector.projectState` mirrors the real entity's full render-time
  animation state onto the **never-ticked** standin — walk-limb position/speed/speedOld,
  `swimAmount`/`swimAmountO`, `wasTouchingWater`, deltaMovement, fall-fly, pose,
  attack/swing/hurt/death and `tickCount` (which drives GeckoLib + vanilla `AnimationState`
  keyframe seek) — through a small set of `@Accessor`/`@Invoker` mixins under
  `mixin/client/accessor/` (all vanilla members, resolve by Mojmap name; note the field is
  `swimAmountO`, letter O). Camel/Frog idle `AnimationState`s are started directly (public
  fields — no accessor); Citadel `IAnimatedEntity` dummies are pinned to `NO_ANIMATION` via
  guarded, cached reflection. `setId` is deliberately NOT used for GeckoLib isolation — GeckoLib
  entities use `InstancedAnimatableInstanceCache`, whose `getManagerForId` ignores the id, so
  isolation is per-object (the per-real-entity cache), not per-id. Intercept at
  the **dispatcher**, not `LivingEntityRenderer`: (1) GeckoLib's `GeoEntityRenderer` extends
  `EntityRenderer` directly, so a LivingEntityRenderer mixin never sees Naturalist/Mermorph-style
  mobs; (2) cancelling upstream means the ~35 NAS/BB model-swap HEAD/RETURN pairs never fire for
  the cancelled render (no ThreadLocal-stack imbalance, no priority ordering games — they apply
  normally to the standin's own dispatch). Re-dispatch with the same camera-relative x/y/z (screen
  position comes purely from them) on a **detached PoseStack copy** of the current top pose (the
  dispatcher's internal push/pop must not unbalance the frame's shared stack when our catch
  swallows a standin failure). Pairings are matched within distance buckets by **body-plan
  similarity** (`pairScore`: bounding-box silhouette + humanoid-rig check via the renderer's
  model — skeleton↔zombie beats skeleton↔chicken; pairs with an identical *visual signature* —
  not just the same `EntityType`, see below — are a heavy-penalty last resort since they render
  as no swap, and buckets still grow until 2 visually-distinct candidates are present). The
  standin also **wears its own real entity's actual gear** (`projectEquipment` — held items +
  armor copied by reference each frame from `real`, not the partner; render-only since the dummy
  never ticks or joins the level; only projected when the disguise's own rig is humanoid, via
  `MasqueradeClientState.isHumanoid`) and mirrors the real entity's `isAggressive` + handedness
  (also sourced from `real`, not the partner), so an armed skeleton's zombie disguise still
  visibly holds its own bow and an unarmed zombie's skeleton disguise stays empty-handed — gear
  travels with the wearer across the swap, never the borrowed identity.
  **Combat pose grafting** (`client/masquerade/MasqueradePoseGraft` + `mixin/client/
  Masquerade{Skeleton,Zombie}PoseGraftMixin`): zombie-family ("reach for target") and
  skeleton-family (bow-draw/punch) attack poses are hardcoded per vanilla model class rather than
  driven by the generic `attackAnim`/`swingTime` state already mirrored above, so a real
  bow-wielding skeleton disguised as a zombie needs its bow-draw pose **grafted onto the zombie
  rig** (and vice versa) or it just shows the wrong family's native stance. TAIL `@Inject`s on
  `AbstractZombieModel.setupAnim`/`SkeletonModel.setupAnim` (explicit `Monster`/`Mob`-erased
  descriptors — each class generates a synthetic wider-erased bridge method for its
  `HumanoidModel<T extends LivingEntity>` override, so an unqualified `"setupAnim"` target is
  ambiguous) overwrite the arm `ModelPart`s with the *other* family's pose math when a
  `ThreadLocal<AttackStyle>` set once per standin in `MasqueradeAnimationProjector.projectState`
  says the **real** entity needs it, gated on `MasqueradeClientState.RENDERING_STANDIN` so a
  normal (non-disguised) skeleton/zombie rendering through the same model classes is never
  touched. Scoped to just these two families — `AbstractSkeleton`↔`Zombie` — since every other
  humanoid pairing (villagers, piglins, players, illagers…) already gets a correct generic melee
  swing for free from the mirrored attack-swing state.
  **Appearance/variant projection** (`client/masquerade/MasqueradeVariantProjector`): gear and
  pose follow the real entity, but a mob's *variant* (wool color, collar color, coat/plumage,
  villager profession) is identity, not behaviour — so it's sourced from the **partner**, like
  the disguise's type itself. Without this every disguise defaults to whatever a freshly-
  `EntityType.create`d instance starts with (e.g. a sheep disguise always renders white). Covers
  Sheep (color+sheared), Wolf/Cat (tame+collar, Cat variant), Fox/Parrot/Rabbit/MushroomCow/
  Axolotl (single variant enum), Panda (main+hidden gene), Horse (color+markings, packed byte),
  Llama (variant+carpet "swag" color), TropicalFish (pattern+base+accent color, packed int), and
  Villager/ZombieVillager (`VillagerDataHolder.setVillagerData` — profession, biome type and
  trade level in one call, works for both since they share the interface) — plus custom name/
  name-visible for any type, sourced from the partner so the nameplate matches the shown
  identity rather than trivially unmasking the illusion. Horse/Llama/TropicalFish need their own
  `@Invoker` accessor mixins (`HorseAccessor`/`LlamaAccessor`/`TropicalFishAccessor`) since their
  packed-variant setters are private; every other listed mob has a public getter/setter already.
  **Quark herd texture / Vanilla Backport biome variant** (Cow/Pig/Chicken) aren't simple NBT —
  BuildingBridges' `VariantCombinerHelper` computes them live from world position (spatial herd
  hash) and persisted VB state, both wrong for a standin (it sits at the *real* entity's
  position, not the partner's, and is a brand new entity). Fixed with a new highest-priority
  override tier in `VariantCombinerHelper` itself: `forceMasqueradeVariant(dummyEntityId,
  texture)` — `MasqueradeVariantProjector` resolves the partner's own true texture via the new
  `getCombinedTexture(LivingEntity)` dispatcher and forces it onto the dummy's id every frame;
  BuildingBridges' existing `Cow/Pig/ChickenRendererMixin` picks it up for free since the
  override lives inside `getCombined()` itself, ahead of even the ritual-forced tier. Piggybacks
  on `VariantCombinerHelper`'s existing `LAST_SEEN_AT_MS` staleness sweep for cleanup rather than
  MixedBlessings needing to notify BuildingBridges when a pairing ends. This is a one-directional
  MixedBlessings→BuildingBridges dependency, made OPTIONAL per CLAUDE.md's "Inter-module
  dependency rule" (2026-07-21 remediation): `MasqueradeVariantProjector` itself no longer
  imports `VariantCombinerHelper` at all — it caches `ModList.get().isLoaded("buildingbridges")`
  into a `boolean` at class-load and only calls `BuildingBridgesVariantCompat` (a dedicated
  `mixedblessings/compat/` class, the sole holder of the hard import) when that flag is true. The
  gate and the import deliberately live in different classes so the compat class is never
  classloaded at all without BuildingBridges present. Without BuildingBridges, the standin simply
  renders whatever texture it would already resolve on its own — no crash, no other Masquerade
  behaviour affected. NoAddedSugar's cub renderer (`buildingbridges.compat.naturalist.
  IBearTameCompanion`) and baby Aerbunny model (`buildingbridges.compat.aether.AerbunnyAnimation`)
  had the same unguarded-import problem; the fix there is `NoAddedSugarMixinPlugin.
  shouldApplyMixin` additionally requiring `buildingbridges` for `BearBabyRenderMixin`/
  `BearBabySoundMixin` and `AerbunnyBabyModelSwapMixin` (so those classes never load without it),
  plus matching `ModList` guards added around the `CubRenderer.invalidate()` and
  `BabyAerbunnyModel::createBodyLayer` call-sites in `NoAddedSugarClient`.
  **Visual-signature pairing**: `MasqueradeVariantProjector.visualSignature(entity)` builds a
  cheap string key (type + variant summary + custom name + baby-ness) reused by both the
  projector (implicitly, by construction) and `MasqueradeClientState`'s pairing bucket logic —
  `countDistinctSignatures` replaces the old plain-`EntityType` count, so two mobs that are the
  same type AND look identical (two default white sheep) no longer satisfy the "2 distinct
  things in this bucket" requirement and the bucket keeps growing (up to `MAX_BUCKET_SIZE`)
  looking for anything that actually looks different, exactly like the existing same-type
  handling already did — just measured at the right granularity. If the whole reachable bucket
  is genuinely one indistinguishable herd, the existing last-resort fallback still pairs them
  (better than leaving them unswapped) rather than a new hard skip.
  Pairings **cycle rather than lock**: each
  ring lives 500–800 ticks, strobe-flickers between true/false form at formation and dissolution
  (`isFlickeredOut`, 4-tick steps as of 2026-07-20 — was 3, slowed to reduce strobe flicker),
  then both sides re-enter the pool with a `REPEAT_PARTNER_PENALTY` so identities migrate over a
  long effect. Failing types self-blacklist for the session. Players are valid pairing candidates
  too, with no special-casing needed: `isHumanoid` already returns true for any `Player`, so the
  existing body-plan scoring already favors pairing them with other humanoid-rig things (other
  players, zombies, skeletons, piglins) — "mob disguise for a player" and "player disguise for a
  mob" both just fall out of the generic pipeline, confirmed by audit 2026-07-20, no new code.
- **"Signal Corruption" glitch swap FX** (added 2026-07-20, `client/masquerade/MasqueradeGlitchFx`
  + `client/particle/{GlitchFleck,GlitchBar}Particle` + `mixin/client/
  MasqueradeModelPartJitterMixin`): a UM-style (measured palette `#FF00DC` core magenta /
  `#1C0B1A` violet-black outline / opaque `#000000` bar) glitch transition on every formation/
  dissolution window, pure MixedBlessings with zero UM/TF dependency. Three layers, all gated by
  `MasqueradeConfig.GLITCH_FX_ENABLED`: (1) budgeted client-only particles (40/entity + 480
  global attempts/sec, sliding 20-tick windows) spawned from bbox-shell points nudged toward the
  camera for depth survival but always clamped back inside `getBoundingBox()` — a flat
  `quadSize` multiplier disconnected from entity size was the original bug (rendered a 1.6-3.2
  block-wide censor bar on ANY mob regardless of size); the bar's half-width is now
  `GLITCH_BAR_HALFWIDTH_FRACTION` of the entity's SMALLEST bbox dimension (billboard-safe — the
  tightest axis bounds a camera-facing square from any view angle) passed through the bar
  particle's otherwise-unused, velocity-forced-to-zero `xSpeed` constructor argument (repurposed
  as a size channel, not a vanilla convention — documented inline). (2) whole-entity positional
  jitter in `MasqueradeDispatchSwapMixin`, re-dispatching the REAL entity (not just the standin)
  through the same detached-PoseStack path during glitch windows — this needs its OWN
  `REDISPATCHING` ThreadLocal guard, separate from `RENDERING_STANDIN`, because
  `RENDERING_STANDIN` is a semantic "this is a projected dummy" assertion the pose-graft mixins
  depend on, not just a recursion guard (a real Sol-caught blocker in the original design). (3)
  per-body-segment jitter via a generic `@Mixin(ModelPart.class)` — HEAD pushes an extra pose
  frame + translates by a small per-part deterministic offset (keyed on
  `identityHashCode(part) + entityId + quantizedTick`), RETURN pops; gated by a
  `MasqueradeClientState.MODEL_JITTER_CONTEXT` ThreadLocal that's null for every non-glitching
  entity (single cheap no-op check system-wide). GeckoLib entities (Naturalist bears, Mermorphs)
  don't get this layer — they render via `GeoBone`, not vanilla `ModelPart` — but still get
  layers 1-2. Exact window-intensity math: formation `age=0..11` → `(11-age)/11`, dissolution
  `remaining=30..1` → `(30-remaining)/29`, both quantized to the same 2-tick step the jitter
  direction hash uses. Full design history + Sol's adversarial critique:
  `reference/session_context/2026-07-20/UM_CASTLE_PLAN.md` and `sol-plan-critique-round1.md`.
- **Reveal-on-touch/hit + reshuffle lock** (added 2026-07-20, `MasqueradeClientState.
  revealEntity`/`checkTouchReveals`/`triggerReshuffleForExpiredLocks` + `client/event/
  MasqueradeRevealEvents`): the viewing player touching a disguised entity's real (undisguised)
  collision box, or hitting it (`AttackEntityEvent`, fist or weapon/tool), immediately reverts
  JUST that entity to true form — only its own `PAIRINGS` entry is removed, its partner's entry
  is untouched (partner disguises read the partner's own real type/variant data, never the
  revealed entity's pairing state, so this is naturally one-sided). The old partner id is still
  stamped into `LAST_PARTNER` (same bookkeeping `dissolve()` does) and the cached `DUMMIES` entry
  is dropped, so a later reshuffle can't immediately re-pick the same partner or leak a stale
  disguise. A 200-tick `REVEAL_LOCKS` entry excludes the entity from `rebuildPairings`' candidate
  pool until it expires; at the exact tick it expires, if the entity is in view right then, an
  off-cycle `rebuildPairings` call runs immediately (rather than waiting for the next periodic
  100-tick cadence) so "reshuffle if still in view" happens right at the 200-tick mark, not up to
  100 ticks later. `AttackEntityEvent` fires inside shared (client+server) `Player.attack()` —
  the handler class is `Dist.CLIENT`-gated (never registered on a dedicated server at all) AND
  filters to `event.getEntity() == Minecraft.getInstance().player` (filters out the distinct
  integrated-server-side firing that also happens in singleplayer), so exactly one reveal fires
  per real attack in every topology. Collision-touch has no vanilla event to hook, so it's
  checked per-tick (AABB intersect) alongside the reshuffle-lock sweep, both added to the front
  of `MasqueradeClientState.tick()`.
- Every `Minecraft.getInstance()` call-site in `mixedblessings` lives in `client/masquerade/*`,
  `client/event/*`, or `mixin/client/*` — audited 2026-07-20 (dedicated-server safety check) and
  still true after the additions above. `MasqueradeServerHandler` (server-side target scramble)
  has zero code overlap with the client-side render-swap system documented here.
- **Target scrambling pitfalls** (`MasqueradeServerHandler`): Brain-driven mobs (piglin, hoglin,
  warden) ignore `Mob.setTarget` — also write/erase `MemoryModuleType.ATTACK_TARGET` (setMemory
  no-ops on brains without it). Never pass null into a `BEHAVIOR_TARGET`-typed
  `LivingChangeTargetEvent.setNewTarget` — `StartAttacking` does `Optional.of(target)` and NPE-crashes
  the server. Exclude an `OwnableEntity`'s owner from scramble candidates.
- Effect icons: 18×18 RGBA at `textures/mob_effect/<registry_id>.png`, auto-picked-up. Sprites
  generated by `tools/generate_mind_effect_assets.py` (PIL, deterministic), but the generator is
  now superseded for final art by the curated `assets/mixedblessings/sandbox_retexture/` pipeline
  (pass-2 Masquerade, pass-1 Vertigo) and refuses to run without `--force` since rerunning it
  would overwrite those curated textures.
