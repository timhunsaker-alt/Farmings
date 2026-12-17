# Waste, biogas and fertilizer

**Status: built** (first draft 2026-11-07): collection in the barn with Phase 1, the compost windrow and the digester with Phase 3
(`multiblocks/compost.md`, `multiblocks/digester.md`), slurry with the pig barn. Same marks as `docs/animals/cattle.md`: **TO VERIFY** is a figure
without a good primary source, **DECISION** is open.

## Idea (Tim, 2026-11-07)
Animals make waste, and the player has to collect it. Collected manure can go to a **methane digester**, to **fertilizer**
production, or **both one after the other**: digest first, then turn what is left into fertilizer.

```
stall / alley -> scraper or gutter -> collection pit -> either:
    A. composting  -> compost / fertilizer
    B. digester   -> biogas -> Wildcatter genset -> grid
                  -> digestate -> separator -> solids -> compost / fertilizer
                                            -> liquid  -> fertilizer (liquid)
```

Route B then A is the "both, one after the other" path: the energy comes out first, and the digested solids and liquid still
become fertilizer. This follows how real farms use a digester and a solids separator.

## Collection (Phase 1: part of the barn)
- Each animal adds manure to its stall or alley over time. Real amount: a lactating Holstein of 567 kg eating about 20 kg of dry
  matter a day made about **44.6 kg of raw manure per day** in a Florida study ([Florida lactating cow manure study](https://agris.fao.org/search/en/records/65dedb077c7033e84bec0a68)).
  The MWPS-18 planning table gives roughly **111 lb (about 50 kg) per day** for a 1,000 lb lactating cow
  ([MWPS-18 manure characteristics](https://dcr.am.virginia.gov/soil-and-water/document/manure-characteristics-mwps-18-1.pdf)).
  Its own note says real values vary by 30% or more. Milk yield predicts manure output better than body weight does for lactating
  cows, and dry cows, heifers and bulls need their own values ([Nennich et al., ASAE 2003](https://core.ac.uk/download/188063935.pdf)).
  Game values come from ASAE D384.2, as reprinted by USDA NRCS, Table 4-5 "Dairy manure characterization—as excreted"
  ([USDA NRCS reprint of ASAE D384.2](https://directives.nrcs.usda.gov/sites/default/files2/1712930943/17165.pdf)). A lactating cow
  makes 60, 67, 74 and 81 kg a day at 50, 75, 100 and 125 lb of milk. A dry cow makes 39 kg and a heifer 24 kg.
  Game: **67 kg a day** for a lactating cow (the 75 lb row), **39 kg** for a dry cow and **24 kg** for a heifer, on a full ration;
  an underfed cow makes less in step. Bulls, steers and retired cows have no row, so they keep the Florida rate of 2.23 kg per kg of
  dry matter eaten *(proposed)*. One manure item stays 50 kg (`Intake.java`).
- Collection is by hand or by machine, not magic. A scraper (a real barn alley scraper) pushes it to a pit. Both are in Phase 1:
  hand-shoveling and a powered scraper on Wildcatter power (decided with Tim, 2026-11-07).
- **If it is not collected**, the stall gets dirty. Dirty stalls lower the cow's health and milk quality, as on a real farm.
  She never dies from it. The size of the effect: "Cows with udder hygiene scores of 3 and 4 were 1.5 times more likely to have major
  pathogens isolated from milk samples compared with cows with hygiene scores of 1 and 2", and somatic cell scores rose with dirtier
  udders ([Schreiner & Ruegg 2003, J. Dairy Sci. 86:3460](https://pubmed.ncbi.nlm.nih.gov/14672175/)).

## Route A: composting
- Manure solids can be composted without extra material when they come from a mechanical separator; presses and centrifuges
  give drier solids than screens ([Oregon State](https://extension.oregonstate.edu/animals-livestock/beef/disposal-animal-mortality-byproducts)).
- Targets: carbon-to-nitrogen ratio 25:1 to 30:1; moisture 50-60% (40-65% acceptable); about **eight weeks** in a windrow turned at
  least five times; turn when the pile drops below 110 F. Raw dairy manure is about 3-4% nitrogen, so it needs a high-carbon
  bulking material (straw, in the game) to keep the nitrogen. Same source.
- Game: a windrow or a bay with a turning machine, a compost product, and a fertilizer item made from it (spec:
  `docs/multiblocks/compost.md`, 2026-11-11). Settled 2026-11-07: fertilizer works as vanilla bone meal. The old open point read: what the
  fertilizer does in the game (faster crops, higher hay yield, anything else); no invented numbers until then.

## Route B: methane digester
- A digester is a sealed, heated, stirred tank where bacteria turn manure into **biogas** (mostly methane and carbon dioxide). What
  is left is **digestate**.
- Figures found (operating temperature, methane share and retention time are now sourced in `docs/multiblocks/digester.md`):
  - dairy manure is about **23 m3 biogas per wet tonne**, worth about **48 kWh of electricity per tonne**: "Dairy manure 23 48 62"
    ([Ontario OMAFA energy yields table](https://www.ontario.ca/files/2025-09/omafa-energy-yields-farm-based-anaerobic-digestion-system-25-015-en-2025-06-04.pdf), Table 1);
  - methane yield **146 L per kg of volatile solids** in a laboratory digester at 25 days' retention (was quoted as 165-191 L in a 21-day
    on-farm cycle; [Tropical Animal Science Journal 2020](https://doaj.org/article/5e6b6618f469415aa0b09149d1b5d9cd)). The game's digester uses
    Ontario's figure above, not this one;
  - retention time 5 to 28 days, depending on the system ([Newfoundland biodigestion fact sheet](https://www.gov.nl.ca/ffa/files/1-Biodigestion-Fact-sheet.pdf)).
- **A check on the numbers:** 67 kg of manure a day at 48 kWh/tonne is about 3.2 kWh of electricity per lactating cow per day. That is small
  next to what a real parlor needs, so one barn's digester feeds a few lights and fans, not a grid. Do not inflate it.
- **Biogas into Wildcatter:** biogas burns in a gas engine-generator. Wildcatter already has gas gensets at 480 V three-phase. Wildcatter 0.6.0
  added the pipe product for it (see "Biogas fuel" below); the gas holder offers it and a Wildcatter gas set burns it (built, Phase 3).
- Digester parts as a multiblock of real parts (spec first): feed pit and pump, digester tank with heating and mixer, gas holder,
  gas conditioning, engine-generator. Spec and build: `docs/multiblocks/digester.md`.

## Separator
A mechanical separator (a screw press or a centrifuge) splits digestate into solids and liquid. Solids go on to composting
(route A); liquid is a liquid fertilizer. Liquid digestate from one Michigan dairy held "on average, 27 pounds of nitrogen, 9 pounds of phosphate and 27 pounds of potash per
1,000 gallons" ([MSU E3080](https://archive.lib.msu.edu/DMC/extension_publications/e3080/E3080.pdf)).

## Time and quantity (decided with Tim, 2026-11-07)
- **Output per game day is one real day's production.** A cow makes about 45-50 kg of manure and one real day's milk per game day.
  Machines are sized to real flows.
- **Machine process times are scaled 15:1**, like the animals (`docs/animals/cattle.md`): a real 8-week compost takes about
  3.7 game days; a real 21-day digester cycle takes 1.4 game days. The ratio is the same config value.
- **Powered scraper is in Phase 1** with the barn, on Wildcatter power (spec first, with its real counterpart and voltage).
- **Fertilizer works like bone meal:** using it advances growth as bone meal does in vanilla Minecraft, on all crops and trees. Amount per use
  and what it works on are decided: **same as bone meal, on all crops and on trees** (Tim, 2026-11-07). The strength per use is that of
  vanilla bone meal; do not invent numbers.
- **Fertilizer by mass (Tim, 2026-11-14):** one use is 10 kg, the mass of a compost item (`docs/multiblocks/compost.md`). The gantry's
  spreader counts a Wildcatter bulk bag of TSP, DAP or MOP (1 t, anything of Wildcatter's in `#c:fertilizers`) as 1,000 / 10 = **100
  uses**. The cab keeps the uses left from an opened bag (saved with it) and opens the next bag only when they run out. Every other
  fertilizer item (bone meal, compost, liquid digestate, another mod's `#c:fertilizers` item) stays one use. The bags work in the
  spreader only, not by hand.
- **Biogas fuel:** Wildcatter 0.6.0 (released 2026-11-11) has a pipe product, `biogas, 60 % CH4`. Another mod offers it on Wildcatter's
  steel pipe through `FluidNode`, and its gas sets burn it derated to 850 kW (Wildcatter `docs/biogas.md`). Farmings builds against
  0.6.0, and its digester offers biogas this way (Phase 3).

## Phasing
- **Phase 1:** collection in the barn (manure item, dirty-stall rule, hand collection and a powered scraper), because it is part of the barn. No
  digester or composter yet.
- **Phase 3:** digester, separator, composting and fertilizer, alongside the field and crop processing, since fertilizer feeds back
  into the field.

## Poultry litter (2026-11-11)
The coop collects poultry litter (`docs/multiblocks/coop.md`): 10 kg items *(proposed)*. It is an input to the
compost windrow (`docs/multiblocks/compost.md`), and goes into the vanilla composter too (`docs/eggs.md`).

### Sourcing pass, 2026-11-12
- Resolved: the hygiene and mastitis effect (Schreiner & Ruegg 2003), the OMAFA yields, digestate nitrogen (MSU E3080).
- Still unsourced: the ASAE D384 table (paywalled), the methane yield and retention range (pages would not load). The 10 kg litter item is a game choice.

## Pig slurry, 2026-11-13 (spec)
Pig manure falls through the pig barn's slats into its pit and is pumped as slurry to a digester feed pit or a slurry store
(`multiblocks/pig-barn.md`); horse manure goes into the stable's bedding store (`multiblocks/stable.md`).
