# Sieges

Wars are won on the ground. Each war has a set of **war zones**: the settlements and regions being fought over. Factions take control of a war zone by **sieging** it: holding its chunks with more fighters than the enemy until the chunks fall.

Back to the [Wars Overview](Wars-Overview.md).

> The numbers on this page are the server's current settings. Staff can change them, so treat them as a guide.

---

## War zones

Capture points and war camps are marked on the web map, and you'll get a warning when you enter a settlement that's a war zone. There are three kinds of war zone:

### Settlement war zones

The whole settlement is the war zone. It has one or more **capture points**:

- the settlement's **home chunk**
- every **fortress chunk** the settlement has

### Region war zones

When a region itself is fought over (and not the settlements in it), a **5×5 chunk area** becomes the war zone. It's placed as close as possible to the region's home chunk without touching any settlement or other war zone. Its single capture point is the **centre chunk** of that area.

### War camps

A faction's **war camp** is a single-chunk war zone. Unlike the other zones, war camps **don't count** towards winning or losing the war. See [War camps](#war-camps) below.

---

## Capturing chunks

### Health

Every chunk in a war zone has **health points (HP)**. When fighters stand in a chunk, a health bar shows its owner and current health.

| Chunk | HP | Points for capturing it |
|---|---|---|
| Normal chunk | 3 | 10 |
| Settlement home | 50 | 500 |
| Fortress | 250 | 250 |
| Region capture point | 500 | 500 |
| War camp | 100 | 250 |

### Who's winning the chunk

Every **15 seconds**, each contested chunk checks which faction has the most fighters standing in it:

- If the faction with the **most fighters isn't the owner**, the chunk **loses** health.
- If the **owner has the most fighters**, the chunk **heals**.
- If both sides have the same number, nothing happens.

**Numbers matter.** The chunk loses or heals **1 HP for each fighter of difference**. Five attackers against two defenders is a difference of three, so the chunk loses 3 HP every 15 seconds.

**Only real fighters count.** You count only if you:

- are a fighter in this war (see [Military Ranks](Military-Ranks-and-War-Lives.md))
- still have at least one [war life](Military-Ranks-and-War-Lives.md#war-lives) left
- are in survival mode
- aren't invisible

### When a chunk falls

When a chunk reaches 0 HP, it's **captured** by the faction with the most fighters in it, and that faction gets the points for it. What happens next depends on the chunk:

- **Capture points** (homes, fortresses and region capture points) are **occupied for good**. They can't be retaken for the rest of the war.
- **Everything else** (normal chunks and war camps) can be taken back. After a capture, its health is reset to a quarter of its maximum, so the old owner has to fight to retake it.

Normal chunks are cheap to take and worth only a few points each. The capture points are what really matter.

### Taking a whole war zone

A war zone falls when **all of its capture points are occupied**. It then belongs to the faction that occupied the most of them.

For example, a settlement with a home and two fortresses falls once all three are occupied. If one faction occupied two of them and another faction the third, the zone goes to the first faction.

Once a war zone has fallen, it stays with its new owner for the rest of the war. War zones decide the war:

- A faction that controls **every** war zone wins.
- In most war goals, a faction that controls **none** loses.

See [War Goals](War-Goals.md) for the details of each goal.

---

## Defenders must be online

A war zone can only be sieged while **at least one fighter of the faction that owns it is online**. This means nobody loses their home while they're asleep.

The neutral zone in a [claim dispute](War-Goals.md#claim-dispute) belongs to nobody, so it can always be sieged.

---

## War camps

During the warmup phase, each faction leader can set up **one war camp** with `/warcamp create <faction>`. A camp must be:

- in the **wilderness**, not inside a settlement
- in the **same world** as the war
- outside all of the war's war zones

A camp structure is built on the spot. It gives your faction a forward base close to the front.

During the war, the enemy can besiege your camp like any other chunk: it has **100 HP** and is worth **250 points** to whoever captures it. Unlike a capture point, a camp can change hands again and again. War camps never count towards winning or losing, and they're removed when the war ends.

---

## Fortress areas

The land around a settlement's **fortress chunks** is backed up when the war starts and **restored** after the war ends, so any damage done there during the siege is undone.
