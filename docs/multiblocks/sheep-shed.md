# Sheep shed and pasture

**Status: spec and build, 2026-11-10 (Tim: "Sheep shed + pasture").** Figures are from `docs/animals/sheep.md` unless marked
*(proposed)*.

## Parts
| Part | Block | What it does |
|---|---|---|
| Shed controller | `shed_controller` | Sits on the floor level, touching the pen. Right-click reads the shed. Runs the flock: homes, feeding, water, pasture. |
| Sheep pen | `sheep_pen` | A straw-bedded floor cell (2/16 high, walked on). The pen is every pen cell joined to the controller. |
| Lambing pen | `lambing_pen` | A floor cell with hurdles drawn on it: a jug for one ewe and her lambs. Part of the pen. |
| Pasture gate | `pasture_gate` | A floor cell set in the pasture fence, touching the pen. The flock goes out and in through it. |
| Hay rack | the barn's `hay_feeder` | Beside a pen cell. Holds hay blocks; filled by hand. |
| Water trough | the barn's `water_trough` | Beside a pen cell. Filled by bucket or pipe, as in the barn. |

The hay rack and trough are the barn's own parts, reused: one part, one recipe, one behaviour.

## Forming (`husbandry/shed/ShedLayout`)
From the controller, every `sheep_pen`, `lambing_pen` and `pasture_gate` cell at the controller's height joined side to side is
the pen. It forms when:
1. a pen cell touches the controller;
2. the pen is at most **256 cells** *(proposed)*;
3. it has at least **3 sheep-pen cells** (room for 2 sheep);
4. at least one hay rack and one water trough touch a pen cell.

Fault messages name the first thing missing. Walls and fences are the player's: the shed does not check that the pen is closed in.

**Capacity:** 1.5 m² per pregnant or lactating ewe (OMAFRA), so **3 sheep-pen cells hold 2 sheep** (`Flock.penCapacity`). A lambing
pen holds one ewe and her lambs. Lambs under weaning age (84 days, was 120; "Normally, lambs should be weaned at approximately 12 weeks of age":
[NMSU Circular 703](https://pubs.nmsu.edu/_circulars/CR703/index.html)) do not count. The controller takes in sheep within
**48 blocks** *(proposed)* that have no shed and are not wild (docs/taming.md), until the shed is full.

**Lambing pens:** about 10% of a 100-ewe flock (Penn State G5). The readout warns when there are fewer. A ewe due within **3 real
days** *(proposed)* is sent to a free lambing pen and stays there for **2 real days** after lambing (was 14). NMSU Circular 703: a ewe with a single
"can be let out of the jug after 24 to 36 hours", and with twins "it is recommended that they remain in the jug for 48 hours"
([CR703](https://pubs.nmsu.edu/_circulars/CR703/index.html)). If no jug is free,
she lambs in the pen.

## Pasture (`husbandry/shed/PastureLayout`)
- **Finding it:** from the gate, the pasture is the ground reached by walking away from the pen. That ground is grass, dirt or open
  walkable cells, stepping up or down at most one block, and it ends at fences, walls, water or anything else a sheep cannot walk on.
- **Limits:** the pasture holds at most **4,096 cells** *(proposed)*. A bigger flood means the pasture is not fenced in, and the
  readout says so.
- **Grass:** the grass blocks in it are what the flock can graze.

## The day
- **Morning to dusk:** if the shed has a pasture and the weather is clear, the flock goes out (game time 0-12,000 of each day;
  *proposed*: any rain brings them in).
  - Each sheep is sent to a grass cell and picks another every 30 seconds, so the flock spreads and grazes.
  - Ewes in lambing pens and lambs younger than 14 real days stay in.
- **Indoors** every animal keeps to its pen cell, lambs and kids to their dam's, so a newborn stays in the lambing pen with her. Until
  2026-12-17 the young had the home but strolled off from it. Game tests lambs_stay_home, kids_stay_home.
  - **Without its dam** (she died, is in the sick pen, or is not in this shed) a lamb or kid keeps to the pens of its own species, by the
    "one species per pen" rule below *(proposed)*: it keeps its pen cell while no other species holds that pen run, else it takes the
    nearest pen cell in a run of its own species, else it has no home and waits loose, as a grown animal with no pen does. The young of a
    dam that has no home wait with her. Game test orphan_kid_in_mixed_shed_stays_home.
- **At dusk, in rain, or when the pasture is lost:** the flock comes home to its pen cells.

## Feeding and water
Each sheep's need per game day is one real day's intake (the cattle rule): `Flock.intakeKgDm`, and water at 2.6 L per kg of dry
matter.
- **On pasture:** a sheep grazes the grass block it stands on, or the nearest one. The block turns to dirt and gives **1.5 kg of dry
  matter** *(proposed, sheep.md)*. Vanilla grass spreads back over the dirt in time.
- **In the shed:** it eats from the hay racks: a hay block is 85 kg of dry matter, as for cattle.
- **Water:** from the troughs.
- **Shortfalls:** how much of the need was met sets the sheep's fed and watered shares. Underfed sheep grow slower, grow less wool
  and give less milk, as the cattle rules have it. No sheep dies of a missed day.

## Not in this pass
- Bedding getting dirty (the barn's manure rule).
- Sheep dogs.
- Moving between several pastures.
- Seasons.

## Loose ends, 2026-11-11 (spec): bedding and manure
- **Manure:**
  - A ewe or ram makes **5 L a day** from 60 kg up, and **3.3 L** under 60 kg (UK planning figures, [SI 2021/77, Schedule 1](https://www.legislation.gov.uk/wsi/2021/77/schedule/1/made)).
  - Lambs make **1.8 L** ("sheep from 6 months to first lambing" in the same table; used for all lambs, *proposed*).
  - 1 L is taken as 1 kg *(proposed)*.
  - The time is counted only while the sheep is housed: in her pen, or out at night or in rain.
- **Bedding straw:** lowland ewes "require 7kg straw bedding each week", about **1 kg a ewe a day** ([Irish Farmers Journal](https://www.farmersjournal.ie/sheep-management-straw-requirements-feeding-space-and-catch-crops-849668)).
- **The shed's bedding store:**
  - The controller keeps a store of soiled bedding: manure plus the straw used.
  - Straw goes in by hand or hopper as loose straw (10 kg) or a straw bale (454 kg), and up to 1,000 kg is held *(proposed)*.
  - While there is straw, each housed sheep uses its 1 kg a day.
- **Mucking out:** a hopper or belt under the controller pulls the store out as **manure items of 50 kg**, as the barn's are. They
  feed the compost windrow and the digester's feed pit.
- **Dirty bedding:** the store holds **64 manure items** *(proposed, as the coop's litter)*. It goes dirty when either is true:
  - the store is full, or
  - the shed has no clean straw.
  Then "scald can become problematic in housed ewes, when straw bedding becomes wet and warm" ([NADIS](https://www.nadis.org.uk/disease-a-z/sheep/lameness-control-in-sheep/)).
  The game uses the barn's dirty-stall rule (`Hygiene`): -1 health a day once half dirty, never below 2 *(proposed, as cattle)*.
- **Readout:** "bedding: N kg straw, M of 64 manure items, CLEAN / DIRTY".

### Built, 2026-11-11 (loose ends)
- **Code:** `husbandry/shed/ShedBedding` is plain Java and unit-tested. The shed controller is a container: straw goes in from the
  sides or top (or by hand), and manure comes out of the bottom.
- **Saved:** the shed now saves its bedding store.
- **Game test:** shed_bedding_fills_and_empties.

### Sourcing pass, 2026-11-12
- Resolved 2 marks from NMSU Circular 703: weaning age 120 to 84 days, and the stay in the lambing pen 14 to 2 real days.
- Still proposed: moving a ewe in 3 days before lambing (CR703 brings ewes into the jug after lambing), the lamb manure figure and
  1 L = 1 kg. The rest are game sizes.

## Goats, 2026-11-13 (spec; Tim: "Share the sheep shed")
- **Small ruminants:** the shed takes in and houses tame **sheep and goats**. The pasture, racks, troughs, bedding store, sheep dog and
  straws work the same for both.
- **One species per pen cell group:** each connected run of pen cells holds one species. The first animal housed sets it; the run is free
  again when it is empty *(proposed)*. A shed with only one pen run takes whichever species comes first. The readout lists pens by
  species.
- **Space:** a sheep takes 1.5 pen blocks, a goat **2** (goats.md, Purdue's 1.9-2.3 m²). Lambing pens are kidding pens for does.
- **Pasture:** both graze grass; a goat beside leaves browses (goats.md), wearing the grass half as fast.
- **Bedding:** goat manure at 1.3% of body weight in dry matter a day (goats.md, NRCS via Univ. of Kentucky).
