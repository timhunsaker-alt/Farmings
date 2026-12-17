# Farmings — Roadmap

Exactly one phase is marked **CURRENT** while one is under way (none is: Phases 3, 4 and 5, the loose ends, new animals and pigs and horses are done). A phase is done when `./gradlew build` and the game tests pass with new coverage for
the phase, PROGRESS.md is updated, and (once it exists) the Field Manual has a page for each new system.

## Phase 0 — Set up — done
1. Docs: CLAUDE.md, VISION.md, GENETICS.md, ROADMAP.md, PROGRESS.md. **Done 2026-11-07.**
2. Skeleton: `common`, `fabric` and `neoforge` modules copied from Tailings, `mod_id=farmings`, group `dev.farmings`, CC0,
   CI that runs `./gradlew build`. Wildcatter 0.4.1 is `compileOnly`, and `runtimeOnly` on NeoForge, as in Tailings.
   `verifyPlainJava` covers `genetics`, `husbandry`, `feed` and `process`. **Done 2026-11-07.**
3. A mod that loads on both loaders next to Wildcatter and does nothing yet. **NeoForge: loads next to Wildcatter 0.4.1 in a
   dev server (2026-11-07). Fabric: builds, not yet run.**
4. Game tests (a NeoForge game-test source set and a Fabric client game test), added when the first real feature needs them.

## Phase 1 — Cattle, one full chain — done 2026-11-09
- Species doc `docs/animals/cattle.md`: sexes, ages, gestation, lactation, feed intake, with sources.
- Cattle with a sex, an age, a breed and a basic genome. A small set of breeds (open decision in GENETICS.md).
- Barn and stalls, a hay feeder and a water trough. Cattle eat hay blocks.
- Milking parlor and a bulk tank with a chiller on Wildcatter power. Spec in `docs/multiblocks/` first.
- Milk goes into the tank, is chilled, and can be taken out as a product.
- Manure collection in the barn (see `docs/waste.md`): a manure item, a dirty-stall rule, hand collection and a powered scraper on Wildcatter power.
- Animal state survives save and chunk unload.

## Phase 2 — Genetics and breeding — done for cattle 2026-11-09 (coat genes and models built 2026-11-09; roan, brindle and PMEL added 2026-11-11)
- Port the plain-Java `genetics` package from FarmChain (see GENETICS.md), with the determinism tests.
- Mating, pregnancy, calving. Sire and dam choice. Breed composition and labels. Visual recipe for coat and markings.
- Records: a herd book showing parents, breed composition and traits.

## Phase 3 — Fields and processing — done 2026-11-11 (PROGRESS.md Step 15; simplifications under Known gaps)
- **Specs:**
  - `docs/crops.md`;
  - `docs/conveyors.md`;
  - `docs/multiblocks/field-gantry.md`, `silo.md`, `feed-mill.md`, `compost.md` and `digester.md`.
- **Tim's choices, 2026-11-11:**
  - forage crops at 15:1 with yields x10;
  - a gantry on rails;
  - belts;
  - a tower silo and a grain bin;
  - a mill and mixer, with rations that matter;
  - compost, a digester, a separator, and biogas to a Wildcatter genset (Wildcatter 0.6.0).
- Crops and hay: a field harvest contraption on rails (spec first), a baler, a conveyor line to a silo.
- Feed mill and ration mixer: rations built from what the animal needs.
- Processing: creamery and cheese room, built from distinct real parts on Wildcatter power.
- Waste: composting and fertilizer, and a methane digester with a separator, either alone or one after the other (`docs/waste.md`).

## Phase 4 — More animals — done 2026-11-11
- Sheep (wool, meat, lambing) — **done 2026-11-10** (`docs/animals/sheep.md`, the shed, shearing shed, wool mill, sheep stalls).
- Wild animals and the taming corral — **done 2026-11-10** (`docs/taming.md`). Every species spawns wild and is tamed in a corral.
- Poultry: chickens, turkeys, quail and ducks (eggs, coop and run, duck pond, broody hens, hatchery, brooder, egg grading, meat,
  feathers and down), with sexes, breeds and genes, at 3 real days per game day; wild, tamed in the corral. **Done 2026-11-11**
  (`docs/animals/poultry.md`, `docs/multiblocks/coop.md`, `docs/multiblocks/hatchery.md`, `docs/eggs.md`).

## Loose ends — done 2026-11-12
The Known gaps from Phases 2-4 (PROGRESS.md Step 16): poultry, straws, sheep, coats, the cold room, compost, Phase 3 built at full
size, the NeoForge client and a sourcing sweep over every doc.

## Phase 5 — The Field Manual — done 2026-11-14 (Step 19, Tim 2026-11-14)
- A sourcing sweep over every TO VERIFY and NOT FOUND figure first.
- An in-game guide (`docs/field-manual.md`): a custom screen with chapters, contents, search, links, item icons and multiblock grids;
  how to play plus the key figures, each checked against its doc at build time; given on first join and crafted from a book and wheat.

## Phase 6 — Animal health — done 2026-11-20 (picked by Tim 2026-11-19; released as v0.2.0, finished in v0.2.1)
Disease, a vet cycle and quarantine. Starts with a spec (real counterpart, sourced values, questions decided on recommendation).
Spec `docs/animal-health.md` and `docs/multiblocks/isolation-pen.md`, approved 2026-11-19 (all eight questions answered with the
recommended option, `docs/questions/animal-health.md`); built the same day.

## Ideas (not scheduled, not in code)
- More species: goats, geese and guinea fowl done (Step 17, 2026-11-13); pigs (with a pig barn and pork curing) and horses (ridden,
  bred for racing on a track you build) done (Step 18, 2026-11-13). The species list is complete.
- Animal health follow-ons (the drawn poses and the leg band are built, v0.2.1 and 2026-12-17): parasites; metabolic disease; scrapie (PRNP) and Marek's (B21) resistance loci.
- Seasons and pasture rotation. (Manure handling and fertilizer were built with Phases 1 and 3: the barn's scraper and pit, the compost
  windrow, the digester and the gantry's spreader.)
- A plain-text genome code (see GENETICS.md; needs a rules check).
- **Easter egg: milk armor** (Tim, 2026-11-07). See `docs/milk-armor.md`.
- **Cheese armor** (Tim, 2026-11-25), milk armor pressed into cheese: built 2026-11-25. See `docs/cheese-armor.md`.
