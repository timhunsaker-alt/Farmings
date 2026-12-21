# Progress

Phases 0-6 are done (docs/ROADMAP.md); the steps below are the history. Requires Wildcatter 0.11.1 (`gradle.properties`).

## Phase 0

- **2026-11-07:** CLAUDE.md, `docs/VISION.md`, `docs/GENETICS.md` and `docs/ROADMAP.md` written, with the CC0 license.
  Decided with Tim:
  - Farmings is a Wildcatter add-on with a hard dependency, built like Tailings.
  - Wildcatter-level realism.
  - Cattle, sheep and chickens first, with sexes and several breeds each; animals eat hay bales.
  - No tractors: field work uses moving contraptions and conveyors.
  - Genetics come from FarmChain's engine, **with no blockchain code**.
  - The repository is public.
- **2026-11-07: skeleton built.** Copied from Tailings: Gradle wrapper, `build-logic`, `common`/`fabric`/`neoforge` modules, CI
  (`./gradlew build`). Package `dev.farmings`; plain-Java packages `genetics`, `husbandry`, `feed`, `process` (empty, with
  `verifyPlainJava`). `Farmings.register` only logs. Wildcatter 0.4.1 is a hard dependency in `fabric.mod.json` and
  `neoforge.mods.toml`.
  - `./gradlew build` passes (needs a Java 25 JVM; there is none installed system-wide on this Mac).
  - NeoForge dev server starts, loads Wildcatter 0.4.1 and logs "Farmings loaded; requires wildcatter".
  - Fabric: jar builds; **not run in a game yet.**
- **2026-11-07: Phase 1 begun.** Decided with Tim: time scale 1 game day = 30 real days; cattle breeds Holstein, Jersey, Brown Swiss,
  Gyr, Angus and Wagyu; Wagyu drop more steaks than Angus (a written exception). `docs/animals/cattle.md` first draft written with
  cited sources; many figures are marked TO VERIFY and five items are open DECISIONS. No code yet.
- **2026-11-07: more decisions.** One milking per game day; hay block = 100 kg; UC Davis water rule; first two calves are heifers.
  Waste added (Tim's idea): manure is collected in the barn, then goes to composting/fertilizer, a methane digester, or both one
  after the other. `docs/waste.md` first draft with cited figures; two big decisions open (output per game day, Wildcatter genset
  burning biogas).
- **2026-11-07: time scale changed to 1 game day = 15 real days.** Output per game day = one real day's; machine times scaled 15:1;
  powered manure scraper in Phase 1; fertilizer acts like bone meal; biogas genset proposed in Wildcatter's Ideas; third calf a
  bull; beef cows not milked; hay block 100 kg fresh weight.
- **2026-11-07: research pass.** Heat cycle, stall and feed-bunk sizes, hay dry matter, mature weights, Gyr, Angus and Wagyu figures
  and beef cut yields added to `cattle.md` with sources. Decided with Tim: alley 3 m; first breeding at 15 months; **nothing is
  sold** (milk and beef are food and ingredients for cheese and other items); fertilizer works like bone meal on all crops and
  trees; milk armor Easter egg (`docs/milk-armor.md`). Still to research: per-breed milk peaks and totals, Gyr gestation, beef
  trait numbers.
- **2026-11-07: barn spec drafted** (`docs/multiblocks/barn.md`): tail-to-tail freestall barn, 3 m scrape alley, powered scraper at
  480 V, collection pit, hay feeders, troughs. Eight open decisions (scraper motor size and passes per day, feeder capacity,
  trough count, water source, roof, stall sizes, manure fork, manure item weight), each with a proposal. No code.
- **2026-11-07: barn spec approved.** Water from a pipe and a bucket; no roof or walls in the structure; a new manure fork tool;
  motor 2.2 kW and one pass a day stand.
- **2026-11-07: Phase 1 step 1 built** (plain Java, no Minecraft code): the genetics port and the husbandry rules, with 35 unit tests
  passing and `./gradlew build` green.
  - `genetics`: eight traits, breed composition (basis points, sums to 10,000), allele pool, heterosis, inbreeding, trait expression,
    deterministic offspring, generation-0 founders, canonical genome string and SHA-256 hash. Keyed by the world seed instead of a
    server secret. Not ported yet: visual and discrete loci, tiers, the Monte Carlo gate.
  - Parity with FarmChain: the tests compare against values produced by FarmChain's own TypeScript (RNG, breeding seed, composition
    averaging, and three whole calves with fixed parents and seeds: alleles, sex and all eight trait scores match).
  - `husbandry`: 15:1 time scale, the six breeds (weight, gestation), stages, first-breeding rule (15 months and 55% weight),
    due and lactation days, first-three-calves rule. `feed`: hay block 85 kg dry matter, intake fractions, UC Davis water rule.
  - **Not built, and why:** the lactation curve (no per-breed peak or total is sourced), intake for calves, heifers and bulls (no
    sourced figure), and Angus and Wagyu baselines (open decision). Stand-in values are marked in `CattleBreed.java`.
  - Founders draw alleles uniformly from the seven-allele pool: that is new in Farmings, not FarmChain's.
- **2026-11-07: Phase 1 step 2 built: the cattle entity.** `CattleEntity` (an `Animal`) holds breed, sex, genome, trait scores,
  birth time, weight, pregnancy and calving state, and saves all of it with the world. Age is counted in game ticks and read
  through the 15:1 scale; the vanilla baby flag is driven from our stage (vanilla's own growth timer is off). Vanilla breeding,
  bucket milking and wheat-tempting are off. Registered on both loaders (attributes, renderer, lang). A spawned animal is a
  Holstein adult that can be bred today.
  - NeoForge game-test source set added (`./gradlew :neoforge:runGameTestServer`, also run in CI). 5 scenes pass: `registers`,
    `cattle_spawns`, `cattle_state_survives_save`, `calf_grows_up`, `bull_does_not_milk`.
  - `cattle_state_survives_save` saves through the same write/read path a chunk unload uses and loads into a new entity; it does
    not unload a real chunk.
  - **Not built, and why:** growth (no sourced weight-for-age curve, so weight is set, not grown), feeding and milking (barn and
    parlor), breeding (Phase 2), Angus and Wagyu animals (no baselines yet), spawn egg and a way for players to get cattle
    (`/summon farmings:cattle` for now).
- **2026-11-07: cattle art for six breeds.** Concept art from Ludo (Holstein, Jersey, Brown Swiss, Angus approved as first drawn; Gyr
  and Wagyu redone) approved by Tim; then a coat texture per breed on the vanilla cow model (`tools/cattle_textures.py`, drawn from
  scratch, deterministic) and a Gyr model with a shoulder hump. Dairy cows that have bred show an udder; calves, heifers, bulls and
  beef cattle do not (a second `_no_udder` texture per dairy breed). Holstein, Jersey, Brown Swiss and Angus are polled (horns
  transparent); Gyr and Wagyu keep horns. The client reads breed and stage from two synced values.
  - `tools/preview_cattle.py` renders a texture on the model without the game.
  - **Fabric launched for the first time**: a Fabric client game test (`./gradlew :fabric:runClientGameTest`) builds a world, spawns
    the six breeds, calves and bulls, and takes screenshots (in `fabric/build/run/clientGameTest/screenshots`). It passes.
  - Calves use the vanilla baby model with the adult coat (no hump on a Gyr calf). Every breed is the same size; real size
    differences would need per-breed models or a scale (not done).
- **2026-11-07: Phase 1 step 3a: the barn's forming rules, as plain Java** (`husbandry/barn`: `BarnLayout`, `BarnGrid`, `BarnPart`,
  `Orientation`). It reads the world through a small interface, tries all eight ways the barn can lie (4 turns, mirrored or not),
  and either forms or names the first thing wrong ("Stall 3 north has no divider on its near side"). 12 unit tests: perfect barns
  of 2 to 12 stalls a side, each rule broken in turn, and all eight orientations.
  - **Spec error found and fixed:** the barn sketch could not be built as drawn (no cell for a divider between two beds). A stall now
    takes 2 cells, so n stalls a side take 2n+1 along the barn. Recorded in `barn.md`; Tim to confirm.
  - Not built yet: the blocks themselves (11 parts, built on Wildcatter's big-part system), the controller block entity, the scraper,
    pit and manure, and the game tests that need them.
- **2026-11-08: Phase 1 step 3b: the barn blocks.** Ten true-size parts on Wildcatter's big-part system (stall bed 1x1x3, divider 1x2x3,
  feed bunk, hay feeder, water trough 2x1x1, alley floor, scraper rail, manure scraper 1x1x3, scraper drive, collection pit 2x2x3),
  the barn controller, and its block entity that runs the forming check once a second. Right-click the controller to read it
  ("Barn: FORMED, 3 stalls a side (6 cows)" or the first thing wrong). A creative tab holds everything (no recipes yet).
  - Game tests (NeoForge, 10 scenes now pass): `barn_forms`, `barn_missing_part`, `barn_part_breaks_whole`, `barn_usual_orientation`.
  - Screenshots from a real Fabric client (`FARMINGS_ONLY=barn ./gradlew :fabric:runClientGameTest`): overview, down the alley,
    corner, and one divider missing. Per Tim's rule (2026-11-08) tests are shown with screenshots and moving things with recordings.
  - **Placeholders:** every block uses a one-box model and a flat `*_placeholder` texture (`tools/make_assets.py (was barn_assets.py)` writes them) and a
    simple collision box. Real models and textures are a separate step for Tim's approval.
  - **Not built:** the scraper moving, the pit holding manure, the drive drawing Wildcatter power, manure, the fork tool (step 3c);
    cows using the barn (stalls, feeding, drinking); crafting recipes; mining tags; the milking parlor.
- **2026-11-08: Phase 1 step 3c: the scraper, pit and manure.**
  - **Manure** item (50 kg) and the **manure fork** (right-click: gathers manure within two blocks, one wear per use).
  - **Scraper pass** (`ScraperPass`, plain Java, 9 unit tests): the blade moves a cell at a time pushing manure ahead of it, empties into
    the pit at the end, returns. One pass per game day, or on a redstone signal into the controller. It moves only while the drive is
    powered; it stops with NO POWER, PIT FULL, BLOCKED or NO SCRAPER, and the controller's readout says which.
  - **Drive** = a real Wildcatter motor (3-phase, industrial voltage, 2.2 kW), wired like Tailings' pump. **Pit** stores up to 384 manure;
    an empty hand takes a stack of 64, a click with an item just reads it.
  - Game tests (NeoForge, **16 scenes pass**): `barn_scraper_pass` (15 manure all reach the pit, blade back at rest), `barn_scraper_no_power`,
    `barn_scraper_blocked` (stops in front of a block, finishes when cleared), `barn_scraper_pit_full`, `manure_fork`, `pit_gives_manure`.
  - Evidence: Fabric client scene with a screen recording and four screenshots (`FARMINGS_ONLY=scraper ./gradlew :fabric:runClientGameTest`;
    recording in `fabric/build/scene-videos/scraper-pass.mov`).
  - **Proposals with no source:** blade speed (20 ticks a cell), fork durability 250, drive 2.2 kW (already in the spec).
  - **Not built:** the drive has not been run on a real Wildcatter grid (tests force it on; no-power is tested), no blade-moving animation
    between cells (it steps a block at a time), manure is dropped by hand until cows exist, dirty-stall health effect (needs cows).
- **2026-11-08: Phase 1 step 4: cows live in the barn.**
  - **Stalls:** the controller gives each housed cow the nearest free stall (one cow a stall; calves are not housed). She walks to it, stands on
    the bed and faces her bunk, and nothing else moves her. The stall is saved with the cow.
  - **Feeding:** a player puts hay blocks in a feeder (up to 4, 85 kg dry matter each) and a water bucket in a trough (1,000 L). Each second the
    controller tends the herd: a cow eats her day's dry matter and drinks (UC Davis rule) from the feeder at her stall and a trough in her row.
    A shortfall is recorded on the cow and never kills her. Manure is made from what she ate (2.23 kg per kg of dry matter, the Florida study in
    waste.md) and drops in the alley in front of her stall as 50 kg items, which the scraper collects.
  - **Found and fixed:** (1) the controller's once-a-second tending never ran for barns whose block position hashes negative (`%` of a negative
    number); now `Math.floorMod`. (2) Cattle planned routes straight through the thin stall dividers because the pathfinder thinks a non-full block is
    walkable; dividers, bunks, feeders, troughs, the drive and the blade now say they cannot be walked through. Both found by tests.
  - Game tests: **25 NeoForge scenes pass, 4 runs out of 4 after the fixes** (new: `cows_take_stalls`, `cow_eats_and_drinks`, `cow_makes_manure`,
    `cow_hungry_without_hay`, `feeder_takes_hay_blocks`, `trough_takes_bucket`, `cow_walks_to_stall`, `cow_walks_in_from_the_pit_end`,
    `cow_stall_survives_save`). 10 new plain unit tests (feeding step, stall layout).
  - Evidence: a screen recording and screenshots of six cows walking into a 4-stall barn (`FARMINGS_ONLY=herd ./gradlew :fabric:runClientGameTest`).
  - **Proposals with no source:** trough capacity 1,000 L (one bucket; one cell is a metre); heifers, bred heifers, retired cows, bulls and steers
    eat at the dry cow's 2.2% of body weight (no figure was found for them); a trough with no water is filled by bucket only (the Wildcatter pipe
    feed is not built yet).
  - **Not built:** milk (so no milk-dependent water or yield), health or growth effects from a shortfall (only recorded), the dirty-stall effect,
    the pipe-fed trough, lying down (cows stand on the bed), calves.
- Step 5a (2026-11-08): `husbandry/Lactation` (Wood's curve scaled to the USDA 2019 totals; 6 unit tests). Stand-ins: Brown Swiss and Gyr shapes. Not built: first-lactation reduction, genome-to-yield link, milk in the entity.
- Step 5b (2026-11-08): milk in the cow. `Lactation.yieldFactor` (milk-yield score over the breed baseline, clamped 0.5-1.5, proposed), `producedKg` (times the less of fed and watered, proposed). The cow has days in milk and an udder that refills once per game day (unmilked milk is replaced, not stacked, proposed), saved with her. 26 of 26 game tests (new: `cow_gives_milk`). Bug found: the "has she calved" check used `calvedTick >= 0`, wrong early in a world; now the flag.
  Not built: calving itself (a cow only calves through the test/display call), a right-click readout, the parlor.
- Step 6 (2026-11-08): breeding and calving, natural service (`docs/animals/breeding.md`, approved). `Breeding` (heat, waiting period, calf sex rule; 4 unit tests), cow heat/conception/calving, bull service in the barn, `CalfCounts`. 31 of 31 game tests (new: heifer_comes_into_heat, bull_serves_cow_in_heat, calf_is_born_beside_dam, first_two_calves_are_heifers, sire_survives_save). Bug found: a backdated conception gave a negative tick that read as "not in calf"; now an explicit due tick. Not built: straws, calf growth. **Evidence gap:** the Fabric client scene `FARMINGS_ONLY=calving` is written and compiles, but the client hung loading resources (no usable display), so there are no screenshots or recording of a calf being born yet; the game tests are the only proof. Re-run on 2026-11-08 with the screen awake: it worked; screenshots calving-before/after and calving.mov exist (sent to Tim).
- Step 7 (2026-11-08): calf and heifer growth (`docs/animals/growth.md`, approved). `Growth` (target curve: birth 6%, 15 months at sourced Holstein 425 / Brown Swiss 379 / Jersey 297 kg, mature at 48 months; gain = curve gain x fed fraction; 6 unit tests) and `CattleEntity.grow`. 35 of 35 game tests (new: calf_grows_to_heifer, underfed_heifer_grows_slower, grown_cow_stops_growing, weight_survives_save). Unsourced: birth 6%, 48 months, Holstein's 0.60 for other breeds. Test caveat: the game tests move time with `advanceForTest`, not a real clock. No screenshots or recording of growth yet (same display problem as calving).
- Step 8 (2026-11-08): straws, as approved in `breeding.md`. Items `empty_straw` and `semen_straw` (`StrawItem`); the genome rides in the item's custom data. 36 of 36 game tests (new: straw_inseminates). Straws never expire and the straw art is a placeholder. No screenshot or recording yet (display).
- Step 9 (2026-11-08): milking parlor and bulk tank (`docs/multiblocks/parlor.md`, approved). Plain-Java layout check and `BulkTank` (7 unit tests), blocks and entities, cows walk to a stall and are milked into the tank, chiller, faults, bucket. 45 of 45 game tests (new: parlor_forms, parlor_missing_part, parlor_milks_cow, parlor_no_power_no_milk, tank_cools_and_warms, bucket_takes_milk, parlor_state_survives_save, parlor_cow_walks_and_is_milked, parlor_milks_a_herd). Bug found by the client screenshots, not the tests: the first cow's 35 C milk made the tank WARM and stopped the other cows; warm now only blocks a new session (Tim, 2026-11-09). Evidence: client scene `FARMINGS_ONLY=parlor` (3 screenshots, 16.75 s recording), sent to Tim. The recorder was filming Tim's own open Minecraft menu; `Filming` now raises the test window first (calving re-filmed). Placeholder art.
- Step 10 (2026-11-09): the cattle finish, approved by Tim in plan mode with his popup answers. Commits 61a07a7, 510279d, 1afd552, 89fec3e and the art commit.
  - Dairy: first-lactation cut (85%), twins (5.02% / 0.68% first calf), stillbirths (12.3% / 5.4%), freemartins (90%), the heat cue (hearts), a right-click readout, castration with shears, the dirty-stall effect (all values proposed).
  - Beef: Angus and Wagyu baselines (proposed), crosses, meat by carcass weight (Penn State figures, 1 item = 10 kg), graded steaks (Select/Choice/Prime by marbling), Wagyu more steaks (Tim's rule).
  - Herd book, pipe-fed trough (Wildcatter WaterUser), milk armor (Hunger + Nausea when spoiled).
  - Creamery (`docs/multiblocks/creamery.md`): pasteurizer, separator, churn, cheese vat, press, aging shelf, bottler; milk fat tracked from each cow to the cheese (Van Slyke).
  - Recipes for every block and hand-made item (`docs/recipes.md`).
  - Art: Ludo materials and icons (`art/source/PROMPTS.md`, `tools/process_art.py`), true-size part models built with Wildcatter's model library and materials (`tools/models/`), a Ludo hair grain on the approved coats. No placeholder texture is left.
  - 112 unit tests and 67 of 67 game tests. Client evidence: scenes showroom, breeding, beef, creamery, armor, parlor, scraper (screenshots and recordings, sent to Tim).
- Step 11 (2026-11-09): the weak spots and the dairy connection, approved by Tim in plan mode with his popup answers. Commits 2138ebf to 3c62431.
  - Barn: the scrape alley is twice the stall rows, open stretches at both ends (barn.md).
  - Cow lane and holding pen link a parlor to its barn; the parlor milks only that barn's cows, who walk the lane, wait in the pen
    (15 sq ft a cow, Dairyland Initiative) and walk home (parlor.md).
  - Coat genes from FarmChain's visual genome (MC1R ED > EBR > E+ > e per UC Davis VGL, dilution, pattern, white, face, polled, hump,
    dewlap, ears), inherited and saved apart from the core genome (GENETICS.md).
  - Cattle model and coats from the genes: one model with gene-driven parts and body blends, tinted hair, white markings cut from 3D noise
    (cattle.md, "Models and coats").
  - Worn milk armor drawn from Ludo milk surfaces (milk-armor.md).
  - Creamery: whey by mass balance; hoppers take bottles, butter and wheels and feed the bottler glass (creamery.md).
  - Food spoilage: FoodKeeper fridge lives, a game day out of the cold (proposed, Tim's choice), spoiled items that sicken, freshness bar
    (food.md).
  - Walk-in fridge: insulated panel box, door, evaporator controller, condensing unit sized by a vendor load table (cold-room.md).
  - Art: Ludo icons for whey and spoiled food; insulated panel, evaporator, condensing unit and cow lane surfaces; lane and pen models.
  - Game tests now let go of their forced chunks when they end (with ~1,300 left forced, the run sometimes ran out of heap on a machine
    short of memory).
  - 141 unit tests and 81 of 81 game tests. Client evidence: scenes coats, armor, dairy (recording), fridge (recording), hoppers,
    showroom, barn.
- Step 12 (2026-11-10): sheep, approved by Tim in plan mode with his popup answers (Merino, Suffolk, Dorper, East Friesian; FarmChain's sheep
  genes plus milk yield; own model and coat genes; shed + pasture; shearing shed + mill; all four wool uses; ewes in the same parlor).
  Commits f4c5a6a to the art commit.
  - Spec with sources (`docs/animals/sheep.md`): 17-day cycle, 147-day gestation, first breeding at 7 months and 65-70% of mature weight,
    breed weights, litters, fleece, micron, staple, yield, East Friesian milk, intake, water, housing, dressing.
  - Genetics for more than one species: `Species`, sheep traits and baselines (proposed), sheep coat genes (agouti, extension, brown,
    spotting, head colour, three-allele sex-influenced horns, coat type, crimp). Cattle values are unchanged (pinned in `CattlePinTest`).
  - The sheep: stages, natural service by a ram, litters of 1-3, fleece growth, hand shears, Dorper shedding, East Friesian milk, lamb and
    mutton chops; its own model with a fleece layer sized by wool growth; coats drawn by `tools/sheep_textures.py`.
  - Sheep shed and pasture (`docs/multiblocks/sheep-shed.md`): pens, lambing pens, the barn's hay feeder and trough reused, a fenced
    pasture behind a gate; out by day, in at dusk or in rain; grazing turns grass to dirt.
  - Shearing shed (`docs/multiblocks/shearing-shed.md`): a powered stand calls in ready sheep, skirts the fleece, presses bales.
  - Wool mill (`docs/multiblocks/wool-mill.md`): scouring bowl (water, lanolin), card, spinning frame, loom, felting table; hoppers chain
    them. Wool uses (`docs/wool.md`): yarn in 16 colours, vanilla wool blocks, warm clothing (freeze-immune), felt panels, udder balm.
  - Sheep milk: sheep stalls in the parlor, one milk kind per bulk tank and per creamery, sheep milk bottles and sheep cheese.
  - Game-test harness: a scene detaches its Wildcatter circuit parts when it ends (87 scenes ran the server out of heap: the solver kept
    reloading released chunks).
  - 170 unit tests and 105 of 105 game tests. Art: 24 Ludo icons (`art/source/PROMPTS.md`), yarn tinted to 16 colours.
- Step 13 (2026-11-10): wild animals and the taming corral (`docs/taming.md`), approved by Tim in plan mode with his popup answers
  (replace vanilla cows and sheep; lure with held feed and a bait block through one-way gates; a corral where animals settle over days;
  breed by biome).
  - Natural spawns are wild and replace vanilla cows and sheep at vanilla weights and group sizes; the breed is matched to the biome.
  - Wild animals follow held wheat or hay, keep 6 blocks from empty hands, and don't breed. Barns and sheds don't take them in.
  - The taming corral: post, one-way gate, bait trough, and the barn's water trough. The bait draws wild animals within 32 blocks.
    After 7 real days fed and watered inside (FutureBeef, yard weaning, 5-10 days), the animal belongs to the corral's owner.
  - `/summon`, spawn eggs and newborns are herd animals *(proposed)*.
- Step 14 (2026-11-11): poultry. Approved by Tim in plan mode, with his popup answers:
  - chickens, turkeys, quail and ducks in one pass, on one shared bird base;
  - 3 real days per game day for birds, and one real day's eggs per game day;
  - a coop with nest boxes and a run, a hatchery with an incubator and a brooder, broody hens and a duck pond;
  - vanilla chickens replaced by wild fowl chosen by biome, tamed in the corral on grain;
  - meat, feathers and down, egg grading and cartons, and litter to compost;
  - 3-4 breeds per species.
  - **Spec:** `docs/animals/poultry.md`, `docs/multiblocks/coop.md`, `docs/multiblocks/hatchery.md` and `docs/eggs.md`. Sources cover
    incubation, laying, weights, feed, space, brooding, dressing and manure.
  - **Time scale:** `TimeScale.of(species)`. Cattle and sheep keep 15:1; birds run at 3:1.
  - **Genetics:**
    - species CHICKEN, TURKEY, QUAIL and DUCK, with the traits egg production, egg weight and broodiness;
    - 13 breeds with proposed baselines;
    - plumage, comb and shell loci, including sex-linked barring and duck brown.
  - **Rules:** `husbandry/poultry` (FowlBreed, Fowl, LayingCycle, Clutch, EggGrading) and `husbandry/coop/CoopLayout`.
  - **The bird:** one `FowlEntity` with a shared model and drawn plumage. It covers growth, mating (a Broad Breasted White tom can't
    mate), laying from the Hy-Line curve, fertile eggs that carry both parents' genes, and slow fall.
  - **Wild:** fowl replace vanilla chickens by biome, and ducks come to rivers and mangroves. The bait trough also takes grain.
  - **Buildings:**
    - the coop, with its run and pond, broody hens and mothers, and litter;
    - the incubator and the brooder;
    - the egg grading table, which packs cartons of 12.
  - **Products:** turkey, duck and quail meat, fried eggs, rotten eggs, down, a down jacket, and litter that goes in the composter.
  - **Tests:** 140 game tests and the unit tests pass. Art: 17 Ludo icons (`art/source/PROMPTS.md`).
- Step 15 (2026-11-11): Phase 3, fields, feed and waste. Approved by Tim in plan mode, with his popup answers:
  - alfalfa, silage corn, timothy and orchardgrass hay, oats and barley, on the 15:1 clock, with yields x10 and seeds from grass;
  - a gantry on rails that tills and plants in one pass, harvests, mows, rakes, bales and spreads;
  - Farmings' own belts and augers, a tower silo and a grain bin;
  - a hammer mill and a TMR mixer, with rations that change milk, growth and eggs;
  - a compost windrow and turner, a digester, a screw-press separator, and biogas into a Wildcatter gas set (Wildcatter v0.6.0 tagged and
    published; Farmings moves to it).
  - **Spec:** `docs/crops.md`, `docs/conveyors.md`, and `docs/multiblocks/` `field-gantry.md`, `silo.md`, `feed-mill.md`, `compost.md` and
    `digester.md`, each with a "Built" section.
  - **Rules (plain Java, unit-tested):** `farm/crops`, `farm/conveyor`, `farm/gantry`, `farm/silo`, `farm/compost`, `farm/digester`, and
    `feed/Feedstuff`, `Ration` and `FeedMix`. `verifyPlainJava` covers `farm`.
  - **Built:** crop blocks and seeds, belts and augers with drives, the gantry (rails, trucks, beam, cab, six tool heads, junction, headland
    stop, swaths), the silo and grain bin, the mill and mixer, ration effects on cattle, sheep and birds, the windrow and turner, the
    digester, gas holder, digestate tank and screw press.
  - **Belt into the barn:** a barn hay feeder takes feed from a belt or straight from the mixer. Belts, the silo and the gantry hand items to
    any piece of a big part (its owner).
  - **Fixed:** the gantry kept its step timer in the cab, which is re-made at every row it moves to, so it ran a row a tick. The timer now
    moves with the cab, and `gantry_runs_on_its_clock` checks that a pass is no faster than its tool's speed.
  - **Tests:** 162 game tests and the unit tests pass. Art: 36 Ludo icons (`art/source/PROMPTS.md`).
  - **Evidence:** the Fabric client scene `fields` (15 screenshots; recordings gantry-sows-corn, gantry-chops-corn-to-silo,
    gantry-mows-hay, gantry-rakes-hay, gantry-bales-hay, mixer-feeds-barn, compost-turned, digester-runs-genset).
- Next: the loose ends, then new animals (each its own plan).

- Step 16 (2026-11-11 to 11-12): the loose ends. Approved by Tim in plan mode, with his popup answers. Commits:
  - 4cd9075: the flaky walking tests;
  - 671ce28: the spec;
  - 1c1b445: poultry;
  - e659b3a: straws;
  - 371675b: sheep;
  - 5693b66: coats;
  - ee2c0b1: cold room and compost;
  - 81aed81 / 61c57b0 / 3088df6 / 9e94bbc: Phase 3 done properly;
  - fc23ad5: the sourcing sweep;
  - then the NeoForge client and evidence.
  - **Poultry:**
    - rotten eggs thrown, giving Nausea;
    - Farmings chicken that spoils;
    - hens per male enforced;
    - Coturnix and Bobwhite no longer cross;
    - foraging on the run, with the grass wearing;
    - Muscovy and Coturnix colour mutants.
  - **One straw for every species.** BBW turkeys breed by fresh straw (30 real minutes).
  - **Sheep:**
    - shed bedding and manure, mucked out by hopper;
    - stillborn lambs;
    - breeding seasons by breed;
    - the Border Collie, wild and tamed in the corral on meat, herding on whistle commands.
  - **Cattle coats:** roan, brindle and PMEL dilution. Colour points and recessive spotting were dropped because sources don't support
    them.
  - **Food:** the cold room holds a temperature, food ages by it, and spoiled food goes into compost.
  - **Phase 3 done properly:**
    - hand raking, and silo losses over time;
    - belts that climb, with the items riding them drawn;
    - the full-size digester tank and TMR mixer;
    - the gantry lifting into one entity and gliding;
    - the gas set carrying a real load (the digester's agitator, 5 kW).
  - **Bugs found on the way:**
    - Farmings crops didn't keep dry farmland, so it turned to dirt under them;
    - goals that count ticks missed steps when ticked every other tick;
    - sheep snagged on gate posts;
    - the cold room's temperature didn't reach the food's credit (caught by its own test);
    - the NeoForge client wouldn't start ("missing client-side handlers: [wildcatter:plc]"). Fixed in Wildcatter 0.6.1
      (released 2026-11-12), and Farmings is on it.
  - **Tests:** 189 game tests and 244 unit tests. Full runs passed three times in a row after the flaky-test fixes.
  - **Client scenes:** `looseends` (dog, coats, plumage, rotten egg), `belts`, and `fields` (the gantry gliding, the full-size machines,
    the gas set under load).
  - **Art:** Ludo icons for raw and cooked chicken and the shepherd's whistle.
- Step 17 (2026-11-13): new animals. Tim chose goats (Saanen, Nubian, Boer) and geese (Embden, Toulouse, Chinese) and
  guinea fowl; pigs and horses wait. Approved in plan mode with his popup answers: goats share the sheep shed, dog and straws; goat milk
  through the parlor's sheep stalls into bottles and fresh chèvre; wild goats replace vanilla goats; geese graze, give down and guard;
  guinea fowl carry pearl, lavender and white genes and give an alarm call.
  - Spec: `docs/animals/goats.md` (new); geese and guinea fowl in `poultry.md`; goat and new-bird sections in `creamery.md`, `parlor.md`,
    `sheep-shed.md`, `food.md`, `eggs.md`, `breeding.md`, `taming.md`.
  - Groundwork: each species says whether it is a bird (a new mammal can no longer fall onto the poultry clock), an unknown breed code
    is refused instead of read as cattle, milk is a kind (cow, sheep, goat) in the tank and the creamery (old saves load), and the
    shed, its pens, pasture, small stalls and the sheep dog work through one `SmallRuminant` face, with a pen run holding one species.
  - Goats: Saanen, Nubian and Boer (`entity/GoatEntity`, rules in `husbandry/Herd`, genes in `GoatLocus`/`GoatGenes`/`GoatLook`):
    seasons by breed, kidding with sourced litter odds and twin birth weights, stillbirths, the polled/intersex link, milk on a Wood
    curve summing to the ADGA totals, goat milk through the small stalls into a goat tank, kid and chevon meat, browsing beside leaves,
    goats in their own pen run, the dog and buck straws, wild goats in vanilla's goat biomes that ram players and hostile mobs.
    Textures by `tools/goat_textures.py`; Ludo icons for the meat and milk. 13 game tests (202 in all), `HerdTest`, `GoatGeneticsTest`;
    client scene `goats`.
  - Chèvre: the creamery's CHEVRE mode for goat milk (pasteurize, set 18 h, drain 16 h at the machine scale, 17 kg per 100 kg, whey
    kept), taken off the aging shelf; goat milk bottles. 2 game tests (204 in all), `ChevreTest`.
  - Geese: Embden, Toulouse and Chinese in the coop: laying seasons, sex-linked dilution and spotting (the white Embden), Chinese white,
    two-thirds of their feed from a grassy run, down, guard geese that charge and bite intruders, wild geese by rivers and on plains.
    6 game tests (210 in all), `GooseGeneticsTest`; client scene `newbirds`.
  - Guinea fowl: the helmeted guinea fowl in pearl, lavender and white (both recessive), seasonal laying, keets, wild in the savannas,
    and the alarm call that brings the coop in. 3 game tests (213 in all).
  - Commits: deeb6bf spec; a75a90b groundwork; ae28b64 goats; c79d5c5 chèvre; f512803 geese; a5a5714 guinea fowl; then evidence.
  - Evidence: client scenes `goats`, `newbirds` and `newanimals` (screenshots), and recordings of the sheep dog driving goats, a wild
    goat ramming a husk, a guard goose biting one, and guinea fowl calling at one.
  - Placeholder-free: goat and bird textures are drawn by `tools/goat_textures.py` and `tools/poultry_textures.py` as the sheep's are;
    the new items have Ludo icons.
  - Open (marked in the docs): a Nubian litter table, lop ears and beards as genes, goat milk fridge life, goose fertile days and adult
    water, guinea water and colour loci by name.
- Step 18 (2026-11-13): pigs and horses. Tim: "since horses are not used for farming they can still be ridden but we should
  also breed for racing." Approved in plan mode with his popup answers: Large White, Duroc and Berkshire in a new pig barn with
  farrowing crates, heat lamps and a slurry pit, rooting only on pasture, bacon, ham, lard and sausage; Thoroughbred, Quarter Horse and
  Arabian replacing vanilla horses, ridden, bred for racing by the MSTN speed gene and traits, with fitness, a stable, coat genes, a
  stud book and a race track.
  - Spec: `docs/animals/pigs.md`, `horses.md`; `multiblocks/pig-barn.md`, `curing-room.md`, `stable.md`, `race-track.md`; notes in
    `breeding.md`, `taming.md`, `food.md`, `waste.md`.
  - Pigs: Large White, Duroc and Berkshire (`entity/PigEntity`, `husbandry/Swine`): growth on the sourced curve, farrowing litters by
    breed and parity with stillbirths, an 84% service, the KIT and MC1R coat genes, cuts (chops, bellies, shoulders, fat, hams by
    weight), boar straws that keep 6 days, wild pigs. 6 game tests (219 in all); client scene `pigs`.
  - The pig barn: slatted pens over a pit, farrowing crates a sow takes 5 days before farrowing until weaning, heat lamps on Wildcatter
    power for piglets, the barn's feeders and troughs, rooting on its pasture, and a slurry pump to a digester feed pit or a slurry
    store. 5 game tests (224 in all).
  - Pork products: salt and the 8-2 cure, a curing rack that cures hams and bellies in a cold room, a smokehouse beside it, country
    hams aged 90 days and sliced, bacon, a lard kettle over fire and a meat grinder for sausage, with sourced shelf lives and Ludo
    icons. 3 game tests (227 in all).
  - Horses: Thoroughbred, Quarter Horse and Arabian on vanilla's `AbstractHorse` (saddles and riding as vanilla), replacing vanilla
    horses wild; the MSTN speed gene, SPEED and STAMINA traits, age and fitness set the ridden pace by the distance galloped; coat genes
    (E, A, Cr, D, G, Rn, SB1) with grey by age; one foal a season; stallion straws. 7 game tests (234 in all); client scene `horses`.
  - The stable: stall floor counted in 12-block stalls, the barn's racks and troughs, a paddock by day where horses graze, straw bedding
    and manure as the sheep shed's; the readout lists each horse's fitness; an underfed horse gains no fitness. 3 game tests (237 in all).
  - The race track: a ring of track blocks with a start gate and finish post; the lap measured along its centre line; races over 402 to
    2,414 m with AI jockeys or riders, timed to the tick along the centre line; places, wins and best times on each horse; the stud book
    with race records and grandparents. 4 game tests (241 in all).
  - Evidence: client scenes `pigs`, `pigbarn`, `horses`, `race` (screenshots); recordings of a sow farrowing in her crate, pigs rooting
    the pasture, the slurry pump emptying the pit, a four-horse AI race over 402 m, and a ridden timed 402 m. The NeoForge client loads
    to the title screen with no errors.
  - Found by the client scenes: AI horses in the outside and inside stalls ran into the rails and stuck, so lanes now keep 1.3 m inside
    the edge and a stuck AI horse is out; a rider moving during the countdown gained ground, so distance now counts from where each
    horse is as the gate opens. The ridden speed checked out: set to 18.39 m/s, the horse moved 18.38 m/s on the straights; the ridden
    402 m took 22.10 s against the model's 21.86 s.
  - Open (marked in the docs): breed-standard heights and weights, a fitness percentage, Thoroughbred MSTN and coat frequencies, a
    lard yield, bacon yield, the 6-week detraining figure.
  - Commits: 45206b0 spec; 6346cec pigs; 87a4b5d pig barn; 482feec pork; a53a96b horses; bc1db31 stable; 415806e race track; then
    evidence.
- Step 19 (2026-11-14): a sourcing sweep, then the Field Manual (ROADMAP Phase 5). Tim picked the manual from Ideas with a sweep
  first; popup answers: a custom guide screen, how to play plus key numbers, given on first join and craftable.
  - Sourcing sweep (872848c): three research passes read the primary source for each of the 231 open marks (177 TO VERIFY, 54 NOT
    FOUND). About 115 remain, each with a note of what was searched; many sites refused the fetch (AAEP, AQHA, MSD article bodies,
    NSW DPI, Missouri, Iowa State, FSIS). Corrections Tim approved: Thoroughbred 454 kg and MSTN C 0.56, Winning Brew 19.54 m/s, mare
    season from 15 April, pig water 9.5 / 17 / 25 L, manure per cow by stage (67 / 39 / 24 kg, ASAE D384.2), dairy intake 3.25%,
    Nubian litter 1.39, Silkie 1.4 kg and 41 g eggs, guinea first egg 28 weeks, corn silage 125 days and grain 130, the growing-cattle
    ration floor 0.29, ewe and doe milk x0.83 on low protein (new), the incubator 25 W, quail water 2.3x feed.
  - Spec (7bd6009): `docs/field-manual.md`.
  - Code (70eed55); pages and evidence (d2374a1): the `field_manual` item (book + wheat; given once on first join, player tag `farmings.manual_given`);
    `client/manual/ManualScreen` (contents with folding chapters, search, links and Back, sheets, icons with tooltips, multiblock
    grids with a key, sized to the window); `tools/make_manual.py` and the `checkManual` build task (dead links, unknown items, stale
    JSON, and any figure not in the page's docs); game tests field_manual_given_once, field_manual_recipe, manual_pages_resolve (244 in
    all). Found on the way: a yearling could be mounted by right-clicking with any item in hand; fixed.
  - Pages: 44 in `docs/manual/` over seven chapters. Grids are drawn from each doc's text and checked against the forming code where
    one exists; spec ids that the built code replaced (pig feeder, nipple drinker, paddock gate) use the shared parts.
  - Evidence: client scene `manual` (contents, cattle, barn, pigs, pig barn, horses, race track, a search), recording
    `field-manual.mov`. NeoForge client loads to the title screen with no errors; the screen itself was exercised on Fabric only (the
    code is common).
  - Doc conflicts the page writing found (pages use the Built figure): barn scraper 2.2 vs 0.75 kW, parlour chiller 2.2 vs 2.6 kW,
    creamery heater 9 vs 12 kW and separator 2.2 vs 1.5 kW, curing room 10 vs 4.5 C and 16 vs 32 sausage links, sheep.md "no straws",
    breeding.md "nothing here is built", goats.md has no Built section.

- Step 20 (2026-11-14): fixes from the review of Farmings' link to Wildcatter (Tim: "Let's make the fixes").
  - Heaters are resistive loads: the pig heat lamp (250 W), the brooder lamp (250 W), the incubator element (25 W) and the batch
    pasteurizer's heater (12 kW, three-phase) were Wildcatter `Motor`s, so they drew at power factor 0.8, took six times their current
    on each start and could stall on a lost phase. They are now `power/ElectricHeater`: P = V^2 / R at power factor 1, as Wildcatter's
    own lamps and heaters (its `LoadBlockEntity`). The separator, churn and vat agitator stay motors. Game test
    `heat_lamp_is_resistive`: a heat lamp on Wildcatter's campfire boiler and turbine reads W = V x A and P = V^2 / R from 250 W.
  - Fertilizer: anything in the convention tag `c:fertilizers` is one fertilizer use in the gantry's spreader; Wildcatter 0.7.0 puts its
    TSP, DAP and MOP bags in it. One bag is one use, as every fertilizer item is (waste.md); see Known gaps.
  - Wildcatter 0.7.0 is required (was 0.6.1): the build and all game tests pass on the released 0.7.0. README, this file's head and
    waste.md's biogas line brought up to date.

- Step 21 (2026-11-14): Farmings' chapter in Wildcatter 0.8.0's quest book (Wildcatter's plan, "Farmings chapter", approved by Tim).
  - Wildcatter 0.8.0 is required (was 0.7.0).
  - Chapter `farmings:farm` ("The farm", order 120, after Getting started) in
    `common/src/main/resources/data/farmings/wildcatter_quests/farm.json`, 13 quests: barn, cattle (the corral), hatchery, heat lamps
    (after Wildcatter's lamp), parlour, scraper, gantry, mixer, digester (after Wildcatter's motor), creamery, biogas into a genset
    (after the digester and Wildcatter's gas genset), fertilizer in the spreader (after Wildcatter's fertilizer), straws (after plastic).
  - The biogas quest uses Wildcatter's own `wildcatter:genset_on_biogas` milestone (the gas set fires it while it burns biogas from the
    pipe); Farmings fires no milestone of its own and no machine class changed. Decisions in `docs/questions/quests.md`.
  - Game tests `quests_valid` (Wildcatter's `QuestRules.problems` empty with the farm chapter loaded) and `quest_biogas_milestone` (the
    digester's gas holder piped to a running gas set, a player beside it: the milestone lands and `farmings:biogas_genset` is done).
    The digester scene's set-up is shared with `genset_burns_farm_biogas`.

- Step 22 (2026-11-14): follow-ups from Tim's answers on the quest book (Wildcatter's plan `elegant-swinging-starfish.md`, "5. Farmings"
  and "6. Paperwork", approved by Tim). Moved to Wildcatter 0.8.1 once it was released.
  - Taming milestone: the corral post fires `farmings:tamed` (`dev.farmings.quest.Milestones`, through Wildcatter's
    `QuestEvents.milestone`) when an animal settles in it, to every player within 64 blocks. "Bring in cattle" asks for it and keeps
    the 4 hay blocks; the corral parts are no longer counted. Game test `quest_tamed_milestone`.
  - Fertilizer by mass: one use is 10 kg (a compost item), so a Wildcatter 1 t bag in `#c:fertilizers` is 100 spreads
    (`Fertilizers.uses`). The cab keeps the uses left (saved as `FertilizerUses`, and carried as it moves or lifts), opens the next bag
    only at 0, and shows them in its readout. Other fertilizer items stay one use; bags stay spreader-only. The spreader quest text
    says so. Game test `spreader_bag_gives_100`: four passes over 45 seedlings spread 45, 45, 10 and 0 from one bag.
  - Time scale: Tim's answer is to keep Farmings' own; removed from Known gaps.
  - Docs: waste.md, multiblocks/field-gantry.md, taming.md, the Field Manual's field gantry page (rebuilt), and
    `docs/questions/quests.md` (earlier decisions accepted or answered; new decisions 8-14).
  - Test spacing: horse scenes now stand 64 blocks apart, as the shed scenes do. A stable takes in horses within 48, and with two scenes
    added `stable_houses_feeds_beds` lost a horse to a neighbour's stable in every full run (it passed alone). Full suite: 249 of 249.

- Wave A (2026-11-19): Tim's answers and release prep. B6 (quests 9-12) and C14 (one `farmings:tamed` key, 64 blocks) accepted and
  recorded in `docs/questions/quests.md`. Bug from the farm short fixed: a 480 V cable on a side cell of the digester tank left its
  mixer unpowered (its terminals were on the bottom centre cell only); any outside face of any cell now feeds it (an internal bus).
  New game test `genset_powers_digester_side_cell` asserts the motor's real volts against the standard's industrial voltage (it failed
  before the fix with the set running); the fields client scene asserts them too. The sheep stall's placeholder texture is replaced by
  a model. CHANGELOG.md and version 0.1.0 for the first public release. Decisions: `docs/questions/wave-a.md`.

- Phase 6, animal health (2026-11-19, Wave B build 1; branch `animal-health-spec`). Spec `docs/animal-health.md` and
  `docs/multiblocks/isolation-pen.md`, approved by Tim the same day (all eight answers the recommended option). Built: twelve diseases
  in every species (plain Java `husbandry/health`), spread by housing with seeded rolls, risk from the HEALTH trait, dirt, feed, teat dip,
  footbath and vaccines; the vet kit (exam, herd check, sick pen, report), CMT paddle and reagent, four drugs with label withdrawals
  (the parlor diverts withheld milk to a waste milk can; condemned meat drops nothing), five vaccines on the cold chain (Marek's through
  the incubator), the footbath, the isolation pen (quarantine and hospital), bulk-tank SCC and HIGH SCC, herd book health pages, the
  notifiable diseases and standstills (opt-in), three world rules on Wildcatter's World Rules screen, five quests and five milestones,
  the Field Manual chapter "Animal health". Ludo: 12 icons (five vaccine caps tinted from one), 4 block faces, 7 sounds. Game tests: 26
  new (`HealthGameTests`), `herd_book_records` expects two pages an animal, `quests_valid` 18 quests; full suite 276 of 276. Client scene
  `health`, filmed. `/farmings rule` sets the rules in any world. Build decisions 9-11 in `docs/questions/animal-health.md`.

- Finish-up 0.2.1 (2026-11-20, branch `finish-0.2`): the animal health gaps closed. Drawn signs (`HealthSigns`, `HealthSignsPose`,
  `HealthSignsLayer`): head low, the limp, a red band on both hind legs under a withdrawal, erysipelas diamonds on pigs (Ludo swatches).
  Dirt for every species (shed and stable bedding, the pig pit, coop litter), cold piglets and chicks, a dam's vaccine in the 6 weeks
  before birth (scours x0.5), weaning opening the BRD window (calves by age). The footbath loses 1 L a dosed animal and draws its level in
  eighths. Game tests: 5 new (`signs_synced_for_drawing`, `piglet_cold_and_dirty_pit`, `dam_vaccine_halves_scours`,
  `weaning_opens_brd_window`, `footbath_level_drops`); full suite 281 of 281. Client films `healthFilms` (six real-time films for the trailer). Decisions 12-17 in
  `docs/questions/animal-health.md`.

- Cheese armor (2026-11-25, branch `cheese-armor`; Tim: "turning milk armor into cheese armor its weaker but lasts longer and is
  edible"). Spec `docs/cheese-armor.md`, decisions 1-14 in `docs/questions/cheese-armor.md` (on recommendation, for Tim).
  - A fresh milk armor piece is set in the creamery's cheese vat (with power) and pressed in the cheese press for `PRESS_TICKS`. It is
    taken from the press as the matching cheese piece. Spoiled milk armor is refused.
  - Stats are copied at load from vanilla iron. It is repaired with cheddar or sheep cheese.
  - It keeps as a cheddar wheel, 14 days or 336,000 ticks, and the cold room chills it. Then it goes "Moldy Cheese …", with Hunger and
    Nausea while worn.
  - Sneak-use eats it: helmet 12, chestplate 20, leggings 17, boots 10 hunger, at 1.04 kg of cheddar a milk bucket and 2.4 hunger a kg.
  - Art: two Ludo surfaces and four Ludo icons; the moldy icons are made by script.
  - Game tests: 4 new (`cheese_armor_iron_stats`, `cheese_armor_from_milk_armor`, `cheese_armor_spoils_later_and_sickens`,
    `cheese_armor_edible`); full suite 285 of 285.
  - Client scene `armor`: adds cheese armor, fresh and moldy.
  - Whey drops (2026-11-26, branch `cheesearmor-film`): while the cheese press holds a load, translucent pale yellow-green drops run
    down its mold (the mod's own `whey_drip` particle, vanilla's drip sprites tinted), so the press reads as pressing.

- Parlor turns (2026-12-02, branch `parlor-turns`; found filming the trailer, Tim chose "the next batch is called after the lane
  clears"). On the one-wide lane, cows walking in met a milked cow walking home head-on and never reached the pen, so a run milked one
  cow. `ParlorControllerEntity.milk()` now milks in turns: a milked cow (or one with no milk) stays in her stall; when every cow in
  the stalls is done and none is walking in, the turn walks home together; a turn of `min(cow stalls, pen capacity)` cows, each to
  her own pen cell, is called only when no cow is in a stall, walking in or walking home. No new parts, saved fields or numbers.
  Game tests: `cows_wait_in_pen` rewritten for turns, 1 new (`cow_walks_lane_in_turns`: four cows on their own AI through two stalls).
- Lane walk (2026-12-02, branch `lane-walk`; `cow_walks_lane_in_turns` failed 2 runs in about 45, Tim chose "merge, then fix stuck
  cows"). A jostled cow could stand for good about 1.5 blocks from a waypoint: the path asked to end within a block of it ended where
  she stood. Cows and sheep now path to a waypoint's own block (`moveTo` reach 0); the cow's `MilkingGoal` skips to the next waypoint
  when she is within a block of it, ticks every tick and uses the sheep's nudge (now the shared `Unstick`, same values). The walk home
  ends on her own barn stall (`ParlorControllerEntity.sendHome`), so the next turn waits until the last turn is back in its stalls.
  No new parts, saved fields or numbers. Game tests: 2 new (`homeward_cow_pushed_off_lane_gets_home`,
  `homeward_cow_pushed_ahead_does_not_turn_back`, both failing on main first); `cow_walks_lane_in_turns` now runs `FARMINGS_REPEAT`
  copies (3 by default) with new cows each; soak 50 of 50.

- **Health record save key (0.3.1, 2026-12-09):** each animal's health record moves from the vanilla `Health` key (hit points; writing
  it there lost hit points on reload and logged a save error per animal) to `FarmingsHealth` (`HealthRecord.SAVE_KEY`). A 0.3.0 save's
  record is still read from `Health`. Game test: `health_key_keeps_hit_points` (hit points and the record survive; a 0.3.0-format save
  keeps its record).

- **Key numbers (0.3.2, 2026-12-17; branch `release-0.3.2`):** Minecraft 26.3 has new key numbers, and `ManualScreen` still compared with
  262 and 263, so the left and right arrows did not turn the sheet. It now uses `InputConstants.KEY_RIGHT` and `KEY_LEFT`. It is the
  mod's only screen, and nothing else in the mod reads a key.
  - Fabric client scene `keys` (`FARMINGS_ONLY=keys`): the arrows on a page of four sheets, the search box, E and Escape. It fails if a
    check does, and it fails against the old numbers.
  - Built against Wildcatter 0.11.1, which both loaders now require. Apart from `ManualScreen` and the version metadata, the jars'
    contents are the same as 0.3.1's.
  - All 31 Fabric client scenes that are tests ran one by one (2026-12-17). Two had been failing in their own test code since before
    0.3.1, the same on Wildcatter 0.10.2, 0.11.0 and 0.11.1; fixed in the test code only, which is not in the jars:
    - `fields` stepped the digester its whole 20-day retention before starting the gas set, so the tank was empty and the mixer had no
      work. It now feeds 5,000 kg after the step, as the NeoForge `genset_powers_digester_side_cell` does; the mixer runs at 480 V on
      the set's power.
    - `poultry` crossed a Coturnix hen with a Bobwhite male, which `docs/animals/poultry.md` forbids, so the egg was infertile. The quail
      hatchling now comes from her own breed's male; `hatchling()` names the pair if an egg is ever infertile.
- **Race gate, young at home, health leftovers (2026-12-17, branch `backlog-wave1`):** the approved backlog's first wave.
  - **Race gate:** `husbandry/racing/GateStalls` matches each horse to its nearest free stall (stalls stay one block wide). Before, a horse
    touching its neighbour's stall could be moved into it or left out: four horses in four stalls gave "3 runners".
  - **The young stay by their dams:** piglets, lambs, kids and foals had their dam's crate, pen or stall as home but never walked to it
    (`Placement.goal` skipped the young). They now follow the grown animals' rule. Calves are unchanged. A lamb or kid with no dam in the
    shed keeps to a pen run of its own species (`ShedControllerEntity.homes`); it used to be given the shed's first pen cell, whoever's it was.
    Likewise a foal with no dam in the stable takes a stall only if no horse holds it, and a piglet with no dam in the barn keeps the place it
    had and is given no new one; both used to be sent to the first cell. A piglet with no home is warm or cold by where it stands.
  - **Orphans:** a calf, lamb or kid whose dam is gone has double the scours risk (`Health.orphan`, `Risk.ORPHAN_FACTOR`).
  - **Marek's sitting pose** is drawn (`FowlModel.sitMareks`, sign `HealthSigns.MAREKS`).
  - **Old footbaths** (placed before 0.2.1) draw their real level as soon as they load.
  - **Docs:** stale status lines and settled DECISION marks corrected in the specs, the roadmap and this file.
  - Unit tests `GateStallsTest` and `HealthModelTest.orphansHaveDoubleTheScoursRisk`. Game tests: 10 new (`race_full_gate`,
    `piglets_stay_home`, `orphan_piglets_stay_home`, `lambs_stay_home`, `kids_stay_home`, `orphan_kid_in_mixed_shed_stays_home`,
    `foal_stays_home`, `stable_orphan_foals`, `orphan_doubles_scours`, `footbath_old_save_shows_level`), `signs_synced_for_drawing` covers Marek's. Client scene `FARMINGS_ONLY=smallfixes` (or `marek`,
    `younghome`, `racegate`), filmed.
  - **Full suites (2026-12-17, on Wildcatter 0.11.1):** NeoForge 304 of 304 at `f3e84ee` (303 of Farmings' own and vanilla's `always_pass`);
    Fabric client, every test scene one game each, 35 of 35 at `79ea6a1` (which adds only the `fields` and `poultry` test fixes). The four
    new scenes only film and print, so their screenshots are still to be looked at. Not yet run against Wildcatter's own Wave 1.
    Merged into main 2026-12-20 (Tim, popup: "Merge all three"), local only.

## Every Minecraft 26 line, groundwork (2026-12-20, branch `multiversion`; plan `MULTIVERSION-PLAN.md` in the workspace root)
Tim's choices (popups 2026-12-20): every 26 line (26.1.x, 26.2, 26.3, 26.4.x) from this one codebase through a small compatibility layer,
26.4.x first, then 26.2 and 26.1.x; full suites on all four lines at each release. The same switch as Wildcatter's (its master,
`e9b80ceb`); no line but 26.3 builds yet.
- **`versions/<line>.properties`** holds each line's Minecraft, NeoForm, Fabric API and NeoForge versions; gradle.properties holds none of
  them now. A line is compiled against its newest patch (26.1.2, 26.2, 26.3, 26.4.1) and declares the whole line: NeoForge
  `[26.4, 26.5)`, Fabric `~26.4`.
- **`-Pmc=26.4`** (settings.gradle) picks a line; with no `-Pmc` the build is 26.3 and names its jars as before. With it, the jars are
  `farmings-<loader>-<version>+<line>.jar`. An unknown line stops the build with the list of lines.
- **`common/src/mc26_x/java` and `/resources`** are compiled beside `common/src/main` for that line only, and the loaders get them with
  the rest of common's sources. For now each holds only `McLine` (the line's name); code that differs between lines will go beside it.
- **Wildcatter:** `wildcatter_version` stays one number in gradle.properties, and the jar comes from Wildcatter's GitHub release.
  Each line will need Wildcatter's jar for that line (`0.x+26.4`), and the release layout for those is not settled yet.
- **The Field Manual check** (`tools/make_manual.py`) reads vanilla's item IDs from the line's client jar: common's `checkManual`
  passes the line's Minecraft version (by hand it reads `versions/26.3.properties`).
- **Checked:** the plain build passes with 322 unit tests (main's 321 and `McLineTest`), and both loaders' jars hold exactly main's files,
  byte for byte, plus `McLine.class`. `-Pmc=26.3` gives the same files under the new names (only the manifest differs). 26.4, 26.2 and
  26.1 compile common against their own Minecraft and stop on the errors the plan lists. The manual check: 49 pages, 0 problems, on 26.3 and
  against 26.4.1's items.
- **Full suites on 26.3 (2026-12-20, `91a94cc`, against Wildcatter 0.11.1):** NeoForge, all 304 game tests pass. Fabric, all 35 scenes
  pass, each run by itself.
- **Still to do for the other lines:** the changes themselves, the test code, the Fabric and NeoForge parts. NeoForge declares
  `[<the build's NeoForge>,)`, so a 26.1.x jar built on 26.1.2's NeoForge would not load on 26.1 or 26.1.1's NeoForge (beta only): to be
  settled in the 26.1.x step.

## Known gaps
- **Animal health:** the calf weaning ages (56 and 205 real days) and the footbath's 1 L drag-out are proposed
  (`docs/questions/animal-health.md` 15-16), and so are the orphan rule's 64 blocks and its leaving out young with no dam on record.
- **Race lanes:** on a 4-wide track with a full gate, the two outer lanes are only 0.34 m apart and the two inner ones 0.06 m (worked out
  on the 145 m test oval), so four horses run overlapping (the stalls are right; the lane rule is unchanged). The inside lanes are also
  shorter, by up to 6% on a 145 m lap: there is no stagger.
- **Quest book:** the Field Manual has no page on the quest book (it is Wildcatter's). `farmings:tamed` stays one key for every
  species, given to players within 64 blocks of the post (accepted by Tim 2026-11-19, C14).
- **Wildcatter fertilizer bags:** a 1 t bag is 100 spreads in the gantry (built 2026-11-14). They still do nothing by hand (Wildcatter
  gives them no crop use), and a part-used bag's uses are lost if the cab is broken.
- **Poultry:** built 2026-11-11 (loose ends): turkey straws (artificial insemination for Broad Breasted White), throwing
  rotten eggs, Farmings chicken that spoils, foraging on the run, Muscovy and quail colour mutants, hens per male, no quail cross.
- **Poultry proposals with no source:**
  - breed baselines and the biome-to-fowl mapping;
  - the feed exponent and the turkey's daily feed;
  - egg weights for Silkie and Mallard;
  - first-egg age for Pekin, Mallard and Muscovy;
  - capacities for nests, perches, grain, litter and the incubator;
  - power for the incubator and the brooder;
  - grade age thresholds;
  - the plumage dominance orders.
- **Phase 3, not built or simplified:**
  - ~~the digester tank and the TMR mixer are single blocks~~ (full size, built 2026-11-12);
  - ~~belts are level only, and items riding a belt are not drawn~~ (built 2026-11-12);
  - ~~the gantry steps as blocks; hand raking~~ (the lift and hand raking built 2026-11-12);
  - ~~the silo takes its whole 10.5% dry-matter loss at filling~~ (over time, built 2026-11-11: 2.5% at fill, the rest in fermenting and
    storage; game test `silo_loss_over_storage`);
  - ~~the scene's gas set runs with no electrical load on it~~ (it powers the digester's mixer, and the scene checks that it does).
- **Phase 3 proposals with no source:** see the *(proposed)*, NOT FOUND and TO VERIFY marks in `docs/crops.md`, `docs/conveyors.md` and
  the five Phase 3 multiblock docs (among them the gantry span, bin and rake/spreader power, the gas holder and digestate tank sizes,
  the press motor and split, ration score shapes and floors, and fish meal and limestone analyses).
- ~~**Flaky game tests**~~ Fixed 2026-11-11: shed scenes stand 64 blocks apart (a shed takes in unhoused sheep within 48), the walking
  scenes poll instead of checking once, a sheep is home only within a block of her pen cell (two let her stop in the gate), and the fowl
  scene has room to flee (the flee goal also tries a shorter run when hemmed in). Three full runs in a row passed.
- **Sourcing pass, 2026-11-12:**
  - Marked lines (proposed, TO VERIFY, NOT FOUND) went from 387 to 337. About 50 marks were resolved with fetched sources, and the
    rest have searches noted at the end of each doc.
  - About 30 values changed in the code to match their sources, among them:
    - quail fertile window 11 days; duck litter 0.11 kg per kg a day; Mallard egg 54 g;
    - pasteurizer heater 12 kW; separator motor 1.5 kW;
    - dry-cow intake 1.95% of body weight; Gyr gestation 286 days; scraper drive 0.75 kW; tank chiller 2.6 kW;
    - Merino clean yield 70%; Suffolk ewe 104 kg; Dorper ewe 77 kg; micron grade boundaries; Dorper season medium;
      weaning 84 days; 2 days in the lambing pen; no shearing within 28 days of lambing;
    - orchardgrass 1.48 kg DM a block; barley 87 days;
    - one auger drive per 9 m; rake 10 km/h; spreader 11 km/h at 0.2 kWh/t; silo unloader 22.4 kW;
    - mixer 2.3 t and 4 minutes;
    - fish meal and limestone analyses;
    - compost moistures.
  - Tim's answers (2026-11-12): ducks hatch 50/50; Dorpers stay polled; the Silkie keeps the European standard's figures; the
    lactating cow's intake stays 2.7%.
- Proposed values with no source are marked in the docs (dirty-stall effect, beef baselines, Wagyu bonus, steak food values, creamery sizes and motor powers, press time, store sizes, the room-temperature shelf life of perishables, the cold room's COP and size limits, lane length, coat founder weights for Jersey, Brown Swiss and Gyr, body proportions).
- The Fabric client game test takes screenshots and recordings. It checks one thing: that the gas set powers the digester's mixer.
- The NeoForge client launches to the title screen (2026-11-12), on Wildcatter 0.6.1, which registers its PLC client handler itself
  (the fix for "missing client-side handlers: [wildcatter:plc]"). Its in-world scenes are all on Fabric's client game test.
- ~~Cattle are textures on the vanilla cow model~~ Fixed 2026-11-09: their own model, coats from the coat genes (cattle.md, "Models and coats").
- Not built: products by pipe, a plain-text genome code, lane collision rails. Built 2026-11-11 (loose ends): the cold room temperature model, spoiled food in compost.
- Sheep, not built: cloth filters. Built 2026-11-11 (loose ends): bedding that gets dirty, sheep dogs, breeding seasons, sheep straws,
  stillbirths for lambs. (Natural spawns were built with taming on 2026-11-10; this line said otherwise until now.)
- Sheep proposals with no source: breed baselines, litter odds shape, fleece-trait swings, grass block 1.5 kg DM, pen and pasture caps,
  shearing time and motor, skirting share, bale size, mill motors, lanolin recovery, carding loss, spin bonus, yarn/cloth/felt sizes,
  balm healing, clothing armor (leather's), body proportions.
