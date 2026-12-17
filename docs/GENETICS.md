# Farmings — Genetics

## Source
The genetics come from FarmChain, Tim's own dairy simulation (`~/farmGame`, backend `packages/genetics`, specs
`003-deterministic-animal-genetics`, `019-breed-genome-alignment`, `021-quantitative-genetics-breeding`,
`022-visual-genome-render-recipe`, and `BREED-SPEC.md`). FarmChain is a deterministic engine: the same parents and the same
seed give the same calf, on any machine.

## The rule: no chain
FarmChain certifies some animals on Solana as NFTs. **None of that comes to Farmings.** Mojang's Minecraft Usage
Guidelines do not allow blockchain integration in the game or NFTs tied to Minecraft content, and mod hosts follow that. So:

- No wallet, mint, token, signing, chain client or chain network call, in code, dependencies or config.
- The genome is plain data stored on the animal (and in the world save). Nothing is uploaded.
- A Farmings animal cannot be minted, sold as a token or tied to a token.
- **DECISION (open, not started):** a plain-text genome code that players could copy between games. It is not built and
  needs a rules check first. Do not start it without asking Tim.

What stays from FarmChain is the *science*: quantitative traits, inheritance, breed composition and a visual recipe.

## What gets ported (plain Java, package `genetics`, no Minecraft imports)
From FarmChain, with the source value copied and cited, not invented:
- **Trait genome.** FarmChain's core eight: milk yield, butterfat, protein, feed efficiency, health, fertility, longevity and
  temperament, as in BREED-SPEC section 8.1. Farmings adds per-species traits as each species doc needs them (wool
  fineness for sheep, egg production for chickens). Each added trait is a **DECISION** until approved. Poultry traits
  egg production, egg weight and broodiness were approved with the poultry plan (Tim, 2026-11-10; `docs/animals/poultry.md`).
- **Breed composition** in basis points that sum to 10,000, with child = average of the parents (BREED-SPEC 7.1), and the
  label rules for purebred, influenced, cross and composite (7.5).
- **Inheritance modes** for visual loci: dominant/recessive, incomplete dominance, codominant, polygenic blend and a
  deterministic seed that picks patterns without changing the inherited phenotype (7.2-7.4).
- **Quantitative breeding** (spec 021) and the **visual recipe** (spec 022): the server resolves the genome, and the renderer
  only draws what the genome allows.
- **Determinism tests.** The same input gives the same output. These tests come across with the code.

## Status of the port (2026-11-07)
Built in `common/.../genetics` with unit tests: the eight core traits, breed composition, Mendelian transmission, heterosis,
inbreeding, trait expression, deterministic offspring and the canonical genome hash. The tests check the results against FarmChain's
own TypeScript on fixed inputs. **Not built yet:** discrete loci (CSN2/CSN3/defects; POLLED is now a coat-gene locus, below),
tier bands, the large statistical gates. The breeding seed uses a world-derived key where FarmChain uses a server secret.

## What changes for Minecraft
- **Sex.** Every animal is male or female. FarmChain's dairy MVP was females; Farmings adds males, mating and sire choice.
  The sex-linked parts of the model are a **DECISION** to settle in the cattle doc.
- **Species and breeds.** BREED-SPEC lists 30 dairy breeds. Farmings starts with a small set of cattle breeds from that list
  (Holstein, Jersey, Brown Swiss, Gyr, Angus and Wagyu, chosen 2026-11-07; `docs/animals/cattle.md`) and adds sheep and chickens with their own real breeds.
  Breed baseline scores are FarmChain's game-balance targets (0-100), not real-world breed averages, and must be
  simulation-tested. Say that in the Field Manual.
- **Time.** FarmChain days are an abstraction. Farmings ties lifecycle (gestation, lactation, age) to Minecraft days with a
  stated ratio in each species doc.
- **Storage.** The genome lives on the animal entity and survives save and chunk unload. A game test proves it.

## License note
Farmings is CC0 (public domain). Porting the engine releases that code and its breeding math into the public domain. FarmChain
itself is unchanged and keeps its own license. Tim confirmed the repository is public on 2026-11-07.

## Open decisions
1. ~~The breed list for the cattle start.~~ Decided 2026-11-07: Holstein, Jersey, Brown Swiss, Gyr (dairy, from FarmChain) plus Angus and Wagyu (beef, no FarmChain baseline; beef traits are open, see `docs/animals/cattle.md`).
2. Sex-linked traits and what a male contributes beyond his genes.
3. Extra per-species traits.
4. Whether a plain-text genome code is ever built (see above).

## Coat genes (built 2026-11-09; Tim chose "new models + coat genes")
The visual loci come from FarmChain's visual genome (BREED-SPEC §7.2-7.4, spec 022). Only the loci the renderer can show are kept. They live
in `genetics/VisualGenome` beside the core genome, **not inside it**. The core genome's canonical string, hash and breeding seed are
unchanged, so every older breeding result holds. A calf takes one allele per locus from each parent, from a generator seeded by the same
breeding seed XORed with a fixed salt (FarmChain salts its visual seed the same way, spec 022 D3).

| Locus | Alleles | Inheritance | Source |
|---|---|---|---|
| `pigment_extension` (MC1R) | ED, EBR, E+, e | ED > EBR > E+ > e | [UC Davis VGL, MC1R](https://vgl.ucdavis.edu/test/mc1r-cattle); EBR is the Holstein Black/Red (Telstar) allele ([VGL](https://vgl.vetmed.ucdavis.edu/test/holstein-mc1r-telstar)) |
| `dilution` | none, light, medium, strong | semi-dominant (mean) | FarmChain §7.2 |
| `pattern_family` | solid, colour-sided, speckled, patch | two patterns layer (FarmChain §7.2); solid over a pattern is solid *(proposed; real piebald spotting is recessive)* | FarmChain §7.2-7.3 |
| `white_coverage` | 0-1000 | polygenic blend (mean) | FarmChain §7.2 |
| `face_white` | none, star, blaze, white face | the whiter shows *(proposed)* | FarmChain §7.3 |
| `horn_status` | polled, horned | polled is dominant | FarmChain §7.2; UC Davis VGL Polled test |
| `zebu_hump`, `dewlap_loose_skin`, `ear_length_shape` | 0-3 | incomplete dominance (mean) | FarmChain §7.2 |

The phenotype follows FarmChain's cross-rendering order (§7.4):
- **Body family** comes from the breed shares: dairy (Holstein, Jersey, Brown Swiss), beef (Angus, Wagyu) or zebu (Gyr). A second family
  is blended when it gives at least 25%.
- **Then the coat:** pigment, dilution, pattern, white, face, horns, and the hump, dewlap and ears.
- **Exact marking shapes** come from a seed taken from the genome hash. They pick among the shapes the phenotype allows, never changing it.

**Founder alleles per breed** (`genetics/FounderAlleles`):

| Breed | Founder alleles | Status |
|---|---|---|
| Holstein | ED mostly, with EBR and e present (Red and White Holsteins exist) | weights *(proposed)* |
| | patch pattern, white 450-900, face none to white face, mostly horned | FarmChain's Holstein entry (BREED-SPEC Appendix A); the 95% horned is *(proposed)* |
| Angus | black and polled | breed standard; 3% e *(proposed)* |
| Wagyu (Japanese Black) | black, horned | breed standard |
| Jersey | E+ with light to medium dilution (fawn), occasional white patches | *(unverified)*; no MC1R survey found |
| Brown Swiss | drawn as ED with medium dilution (grey-brown) | *(unverified)* |
| Gyr | red to speckled with white 300-800, horned, hump 3, dewlap 3, ears 3 | from the breed description; alleles *(proposed)* |

**Coat colours** (`VisualPhenotype.coatRgb`, *proposed tints*): black, red, or wild type (reddish brown), lightened a fifth of the way to
cream per dilution step.

**Animals with no coat genes:** an animal saved before this, or a straw filled before it, gets coat genes drawn from its own breed mix,
seeded by its genome hash, so they are always the same. New straws carry the bull's coat genes.

**Where it shows:** the readout, the herd book (a genes page per animal since 2026-11-21: both alleles at MC1R, horns, pattern, white
and face, with what the pair shows and carries), and the renderer (cattle.md, "Models and coats").

**Tests:**
- `VisualGenomeTest`:
  - Ed x e gives all black, and e x e gives red;
  - carrier x carrier gives a quarter red, and polled x horned gives all polled;
  - the dominance order, blends and layers;
  - breed founders, the F1 body blend, packing, saving and the fallback.
- Game test `coat_inherited`.

## Sheep (built 2026-11-10; Tim chose FarmChain's sheep list plus milk yield)
- **Species.** A genome now names its species through its schema: `farmings.cattle.genome.v1` (unchanged) or
  `farmings.sheep.genome.v1`. `Species` lists each species' core traits. Cattle keep exactly the eight dairy loci, so every cattle
  canonical string, hash, calf and score is unchanged; `CattlePinTest` pins values taken before the change.
- **Sheep traits:** FarmChain's proposed sheep gene list (`packages/genetics` gene-catalog: wool_yield, fleece_quality,
  feed_efficiency, health, fertility, longevity, temperament, hardiness), plus milk_yield for dairy sheep (Farmings' addition).
  FarmChain marks its non-dairy lists as proposed, and so do we. New allele codes: WY, FQ, HD (same seven-step effect ladder).
- **Breed baselines** (0-100, all *proposed*; FarmChain has no sheep breeds), in `Breeds`:

| Breed | wool | fleece | efficiency | health | fertility | longevity | temperament | hardiness | milk |
|---|---|---|---|---|---|---|---|---|---|
| Merino | 95 | 95 | 60 | 60 | 45 | 70 | 70 | 65 | 20 |
| Suffolk | 45 | 45 | 75 | 70 | 75 | 60 | 65 | 60 | 30 |
| Dorper | 10 | 10 | 85 | 85 | 70 | 75 | 75 | 95 | 30 |
| East Friesian | 55 | 50 | 60 | 55 | 90 | 60 | 80 | 45 | 95 |

- **Heterosis** for the new traits *(proposed)*: wool_yield 200 bp (like milk yield), fleece_quality 0 (like the milk components),
  hardiness 600 (a fitness trait, like health). Inbreeding penalty 500 bp, as for every trait.
- A cattle parent and a sheep parent cannot breed (`Offspring` refuses).
- **Coat genes** (`SheepLocus`, `SheepGenes`, `SheepLook`), sources in `docs/animals/sheep.md`:
  - agouti: white/tan A^Wt dominant over non-agouti;
  - extension: dominant black E^D masks agouti;
  - brown: recessive (moorit);
  - spotting: dominant, shows only on a coloured sheep;
  - head colour: white, mottled or black, a blend *(proposed)*;
  - horns: three alleles, polled dominant, sex-limited horns (Merino rams horned, ewes polled), horned; a polled-carrier ram grows scurs;
  - coat type: wool, part hair or hair, a blend *(proposed)*;
  - crimp: drawn only.
- They inherit like the cattle coat genes: one allele from each parent, drawn from the breeding seed with the same salt.
- **Founders:** all four breeds are white. Suffolk and Dorper have black heads, Merino is H^L/H^L, the rest are polled, and Dorper is
  a hair sheep. 5% hidden non-agouti and brown *(proposed)*.
- Natural wool colours for fleece and yarn: white, black, brown, and grey for a spotted coloured sheep or a black one past two
  years *(proposed age)*.

## Coat genes, loose ends, 2026-11-11 (spec): roan, brindle, PMEL dilution
Research for this pass changed two parts of the plan:
- **Colour points:** no source describes a "colour points" trait in cattle (NOT FOUND; searched again 2026-11-14, the pages did not load), so the game doesn't add one.
- **White spotting:** this was going to become a single recessive gene. But Holstein spotting is multifactorial: "Rather than being
  determined by a single Mendelian-effect variant" ([Jivanji 2025](https://pmc.ncbi.nlm.nih.gov/articles/PMC12617462/); OMIA 000214
  lists it as "Multifactorial"). PATTERN keeps its layered rule.

New and changed loci:

| Locus | Alleles | Inheritance | Breeds | Source |
|---|---|---|---|---|
| ROAN (KITLG) | + / R | incomplete dominance: R/+ is roan (white hairs through the colour), R/R is white | Shorthorn, Belgian Blue | [OMIA 001216](https://omia.org/OMIA001216/9913/) "Autosomal incomplete dominant"; Belgian Blue "black spotted (rBlrBl), blue spotted (rBlrWh) or white (rWhrWh)" ([Durkin 2012](https://www.gigauag.uliege.be/upload/docs/application/pdf/2019-05/durkin_nature_2012.pdf)) |
| AGOUTI (ASIP) | A+ / Abr | Abr is dominant, and shows only on wild-type E+. ED and e/e hide it | Highland | "A separate gene controls brindling (either A+ or Abr) in combination with wildtype red (E+)"; "dominant black (ED) will mask all evidence of brindling as will homozygous recessive red" ([AHCA](http://highlandcattleusa.org/wp-content/uploads/2025/11/Color-Coat-Genetics-7-24-1.pdf)) |
| DILUTION (PMEL) | + / Dc / Dh | semi-dominant: one Dh is dun, two are silver dun; Dc is the stronger Charolais allele | Charolais, Highland, Galloway, Simmental, Hereford, Japanese Brown | "the alleles at the Dilute locus are actually co-dominant" (AHCA); "semi-dominant color dilution" ([OMIA 001545](https://omia.org/OMIA001545/9913/)); the dose effect is confirmed: PMEL is semi-dominant (PMID 22524257). The Dc/Dh names and Dh in Simmental and Hereford are still **TO VERIFY**: snippet, "All Charolais cattle possess the Dc variant"; Dh "found in the Highland, Galloway, Simmental, and American Hereford"; "inherited as an incompletely dominant trait" ([UC Davis VGL](https://vgl.ucdavis.edu/test/cattle-dilution); page refused the fetch, again on 2026-11-14. OMIA names no alleles and lists "Autosomal recessive") |

- **The old DILUTION locus:** it stays, as the breed-shade modifier that gives the Jersey's fawn and the Brown Swiss's grey-brown
  *(unverified, as before)*. PMEL is a separate locus. Shown dilution is the old locus's value plus PMEL's strength (+ 0, Dh 1, Dc 2),
  at most 3 (strong), so the four existing tints stay. (Changed from the first draft of this section, which would have turned DILUTION
  into PMEL. That would have changed how the Jersey and Brown Swiss look.)
- **Brindle drawing:** brindle is drawn as dark vertical stripes over the coat, on E+ only. Roan is drawn as a white-hair speckle over
  the whole coat.
- **Founders:** none of the game's six breeds carries roan or brindle, so all six are +/+ and A+/A+.
  - For dilution, Wagyu carries Dh at 10%, standing for the Japanese Brown's PMEL allele *(proposed; OMIA lists Japanese Brown, a
    different Wagyu line)*.
  - New breeds that carry these genes come with the new-animals pass.
  - Until then, the genes are reachable by `/summon` with genes and in the game tests.

### Built, 2026-11-11 (loose ends)
- **Loci:** ROAN, AGOUTI and PMEL, appended after EARS. Older animals load with the wild type.
- **Look:** `VisualPhenotype` carries roan (0-2) and brindle.
- **Renderer:** draws brindle stripes and roan masks under the white patterns. The masks are from `tools/cattle_textures.py`:
  `brindle.png`, `white/roan_1.png` and `white/roan_2.png`.
- **Unit test:** CoatLooseEndsTest.

### Sourcing pass, 2026-11-12
Resolved 0 marks. The Dc/Dh names now carry the UC Davis snippet and URL (the page refused the fetch), still **TO VERIFY**. Colour points
stays NOT FOUND. The other marks are game rules (allele weights, tints, heterosis, layering).
