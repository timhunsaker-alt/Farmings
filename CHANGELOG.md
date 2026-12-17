# Changelog

## Unreleased

Requires Wildcatter 0.11.1.

- **Fixed: the race gate left horses out.** A horse is wider than a stall, so with the stalls side by side a horse could be moved into its
  neighbour's stall or be left out of the race. Each horse now takes the free stall nearest to it, so a horse in every stall means a runner
  from every stall. If more horses stand in the stalls than there is room for, the gate tells you how many it left out. It does not count a
  horse that stands just in front of or behind a full row: that one is not in the race.
- **Fixed: piglets, lambs, kids and foals wandered off.** They now keep to their mother's place indoors: piglets to the farrowing crate under
  the heat lamp, foals to the mare's stall, and lambs and kids to the lambing pen, then to the pen she moves to two real days after the
  birth. Until they are two weeks old, lambs and kids stay in the shed while she is out grazing. Foals go out to the paddock by day.
- **Young without their mother** keep to a place of their own: a lamb or kid to a pen of its own kind, a foal to a stall if one is free, and
  a piglet to the crate or pen it had.
- **Marek's disease shows:** a chicken with it sits with one leg stretched forward and the other back, and gets up only to walk.
- **Orphans need care:** a calf, lamb or kid under 30 real days old whose mother has died or is more than 64 blocks
  away gets scours twice as often.
- **Fixed: old footbaths looked empty.** A footbath placed before 0.2.1 now shows its real water level as soon as you load the world.

## v0.3.2 (2026-12-17): the Field Manual's arrow keys

Requires Wildcatter 0.11.1.

- **Fixed: the left and right arrow keys turn the Field Manual's pages again.** Minecraft 26.3 numbers its keys differently, and the
  manual still used the old numbers, so the arrows did not turn the page. In the search box they move the cursor, as before.
- **If you come from Wildcatter 0.10:** its machines now take pipes and cables only at their real ports, so some of your runs may need
  moving. Wildcatter's changelog says which.

Nothing else in Farmings has changed. Your animals and buildings from 0.3.1 load as they are.

## v0.3.1 (2026-12-09): saves and the parlor lane

Requires Wildcatter 0.10.2.

- **Fixed: farm animals lost their hit points on every reload.** Each animal's health record (its cases, treatments and vaccines) was
  saved under the game's own `Health` key, which holds hit points, so a reloaded animal came back at full health and the server logged
  a save error for every animal in a saved chunk. The record now has its own key (`FarmingsHealth`). A world saved by 0.3.0 still loads
  its records; its animals' hit points were already lost and start full.
- **Fixed: the parlor milked only one cow a run.** Cows walking in met the milked cow walking home head-on on the one-wide lane and
  never reached the holding pen. Cows now come in turns of one a stall: a milked cow waits in her stall, the whole turn walks home
  together, and the next turn is called once the lane is clear.
- **Fixed: a cow jostled off her lane waypoint could stand still for good**, still "walking home", and hold up every later turn. A cow
  now walks to each waypoint's own block, goes on from the next waypoint if she is pushed past one, and gets a small nudge if she makes
  no headway. The next turn now waits until every cow of the last turn is back in her barn stall, not just off the lane.

## v0.3.0 (2026-12-01): cheese armor and the genes page

Requires Wildcatter 0.10.2.

- **Cheese armor:** set a fresh milk armor piece in the creamery's cheese vat and take it from the press as cheese armor. It has iron's
  stats and keeps 14 game days before it goes moldy. Sneak-use one in your hand to eat it (helmet 12 hunger, chestplate 20, leggings
  17, boots 10). While it presses, whey drips from the press.
- **The herd book's genes page:** a page per animal with both alleles at MC1R, horns, pattern, white and face, and what the pair
  shows and carries.
- **Quest book fixes (the Built From Scratch check, 2026-11-26):** built against Wildcatter 0.10.2. Teat dip crafts again: its recipe
  made 64 bottles of an item that stacks to 16, so it made nothing; it makes 16. Milk quality needs `wildcatter:chlor_alkali` (the dip's
  chlorine); the footbath needs only herd health (its zinc sulfate is zinc, salt-dome sulfur and water, nothing from the fertilizer
  plant); the isolation pen's quest ticks for anyone near it while it stands, not only at the moment it first formed. New check scene
  `quest_items_reachable`, and scenes for the teat dip clicked into a parlor and the isolation pen's milestone.

## v0.2.1 (2026-11-20): animal health, finished

Requires Wildcatter 0.8.1 or later.

- **Signs you can see:** a sick animal stands and walks head low; a lame one limps, nodding its head; a treated animal wears a red band
  on both hind legs until its withdrawal ends; a pig with erysipelas shows red-purple diamond patches. Nothing gory.
- **Every housing counts dirt:** dirty shed and stable bedding, a full pig pit and full coop litter now raise disease risk, as a dirty
  cow stall already did.
- **Cold, weaning and the dam's vaccine:** cold piglets and chicks get scours twice as often; weaning a calf opens the shipping-fever
  window; a cow, ewe or doe vaccinated in the 6 weeks before giving birth halves her young's scours risk.
- **The footbath empties:** each animal through carries a litre out, and the liquid you see falls with it; top it up before 60 L
  (a water pump's pipe does it for you).
- **Fixed:** sheep housed on dirty bedding now count the dirt toward disease (it read as clean before).

## v0.2.0 (2026-11-19): animal health

- **Disease:** twelve real diseases (mastitis, shipping fever, scours, foot rot, overeating disease, swine erysipelas, coccidiosis,
  Marek's disease, strangles, and three notifiable ones off by default). They spread inside a barn, shed, coop, pig barn or stable; dirty
  stalls, poor feed and the HEALTH gene raise or lower the risk. Sick animals cough, limp, walk slower and give less; they never die of it
  unless the `disease_deaths` world rule is on.
- **The vet cycle:** a vet kit (temperature, diagnosis, herd check, sick pen, report), the CMT paddle, drugs with real withdrawal times
  (withheld milk goes to a waste milk can, condemned meat drops nothing), five vaccines that keep only in the cold room, teat dip, a
  footbath, bulk-tank somatic cell counts, and health pages in the herd book.
- **Quarantine and the sick pen:** the isolation pen; tamed animals near one wait out 30 real days in it.
- **World rules** `disease`, `notifiable_disease` and `disease_deaths` on Wildcatter's World Rules screen and by `/farmings rule`; worlds
  saved before start with disease off.
- Five quests, a Field Manual chapter, new icons and sounds.

## v0.1.0 (2026-11-19): the first public release

Farmings is a Wildcatter add-on (Minecraft 26.3, Fabric and NeoForge) for raising animals and growing crops the way a modern farm does.
It needs Wildcatter 0.8.1 or later. The full build history is in `PROGRESS.md`.

### What is in it
- **Animals with a sex, a breed and a genome:** cattle (Holstein, Jersey, Brown Swiss, Angus, Wagyu, Gyr), sheep (Merino, Suffolk, Dorper,
  East Friesian), goats, pigs, horses, and poultry (chickens, ducks, turkeys, quail, geese, guinea fowl). Coats, fleece and plumage come
  from their genes; breeding, pregnancy, growth and lactation run on real figures (sources in `docs/animals/`). Straws for artificial
  insemination, herd and stud books.
- **Wild animals and the taming corral:** wild herds replace vanilla spawns; bait them through a one-way gate and they settle into the herd.
- **Buildings on Wildcatter's grid:** a freestall barn with a manure scraper, a milking parlor and bulk tank (cows, ewes and does), a
  creamery (pasteurizer, separator, churn, cheese), a cold room, a sheep shed and shearing shed, a wool mill, a coop and hatchery, a pig
  barn with heat lamps and a slurry store, a stable and a race track.
- **Fields:** a field gantry on rails that sows, mows, rakes, bales and spreads; corn, alfalfa, oats and more; conveyors and augers; a
  tower silo and grain bin; a feed mill and TMR mixer.
- **Waste to power:** compost windrows and a 3 x 3 x 3 digester whose biogas holder feeds a Wildcatter gas set.
- **Quest book chapter** in Wildcatter's quest book (milestone `farmings:tamed`) and an in-game Field Manual.

### Since the last build (2026-11-19)
- **Fixed:** a 480 V cable touching any outside face of the digester tank now powers its mixer (before, only a cable under the tank's
  bottom centre did, so a cable on a side cell left it unpowered). Game test `genset_powers_digester_side_cell`.
- **Art:** the sheep stall has a real model (a headlock yoke and feed trough on a matted standing); no placeholder texture is left.
- Tim's answers recorded: the quest decisions (taming milestone one key for every species, players within 64 blocks; Wildcatter fertilizer
  bags 100 uses) are accepted.
