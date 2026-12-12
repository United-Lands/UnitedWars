# Wars: An Overview

UnitedWars lets settlements and countries go to war with each other over land and independence. A war isn't just a free-for-all: it has a clear **war goal**, two sides (called **factions**), marked **war zones** to fight over, and a set of conditions that decide who wins.

This page explains how wars work. For more detail, see:

- [Military Ranks and War Lives](Military-Ranks-and-War-Lives.md): who actually fights, and how many deaths you can afford
- [War Goals](War-Goals.md): the different kinds of war and what's at stake in each
- [Sieges](Sieges.md): how war zones are captured

> The numbers on these pages are the server's current settings. Staff can change them, so treat them as a guide.

---

## The short version

1. A leader spends **mobilisation** to create a **war book**, writes down the reasons for the war and declares it.
2. During the **warmup phase**, both sides prepare: they invite allies, hire mercenaries and set up war camps.
3. The war goes **active** for up to **3 days**. Players with a **military rank** earn points for their side by fighting in war zones, killing enemies and capturing chunks.
4. The war ends when one side meets a win condition or when time runs out. The winner gets whatever the war goal promised: a region, a settlement, independence or a whole country.

---

## Who takes part?

Wars are fought between **factions**. Each war starts with two factions, led by the settlement or country that declared the war and by its target. Depending on the war goal, other countries and settlements can be invited to join a side.

**Only players with a military rank actually fight.** If your settlement or country is at war but you don't have a military rank, you're a civilian: you can't earn points, you don't count in sieges and the special war-zone PvP rules don't apply to you. Your leaders give out military ranks. See [Military Ranks and War Lives](Military-Ranks-and-War-Lives.md).

### Mercenaries

A faction leader can also hire individual players from outside the war as **mercenaries**. A mercenary:

- needs a military rank of their own
- can't already be fighting in another war
- can't be from a settlement or country that's part of this war

Each faction can hire up to **5** mercenaries. If a mercenary's own settlement or country later joins the war, they're released from their contract automatically.

---

## Declaring a war

### Mobilisation

Every war costs **mobilisation**, a resource each settlement and country builds up over time. Mobilisation starts at **20**, grows by **1 per day** and is capped at **100**.

| War goal | Cost |
|---|---|
| Conquest | 30 |
| Subjugation | 30 |
| Revolt | 30 |
| Claim dispute | 10 |

### The war book

Most wars are declared with a **war book**:

1. Run `/war book <war goal> <target>`. This checks that the war is allowed, then asks you to confirm the cost. **Mobilisation is spent as soon as the book is created.**
2. Open the book and write your reasons for the war. Everyone sees them when the war is declared.
3. Sign the book. Its title becomes the **name of the war**: 3–40 characters, using only letters, numbers, spaces, apostrophes and hyphens. To use a longer name, rename the signed book at an anvil.
4. Hold the book and run `/war declare`.

If the declaration fails (for example because the target is now protected), you keep the book and can try again later.

Only certain ranks can declare war: a **country leader** for conquests and subjugations, and a **settlement mayor** for revolts. Claim disputes don't use a war book; they start automatically. See [War Goals](War-Goals.md#claim-dispute).

---

## The phases of a war

### 1. Warmup

Once a war is declared, it's announced to the whole server and enters its warmup phase. This is the time to prepare:

- **Invite allies.** Faction leaders can invite other countries or settlements to their side, if the war goal allows it. The invited leader has to be online to accept. Invitations are only possible during warmup.
- **Hire mercenaries.**
- **Set up a war camp.** Each faction leader can place one war camp in the wilderness, in the same world as the war and outside any of its war zones. A camp structure is built there, which the enemy can capture during the war. See [Sieges](Sieges.md#war-camps).
- **Hand out military ranks.** Military ranks can still be changed during warmup, but not once the war is active.

When the warmup ends, the server checks that the war still makes sense. If the target has changed hands or no longer exists, the war is cancelled and ends as a draw.

### 2. Active war

The war runs for up to **3 days**. Your faction earns points in three ways:

| Action | Points |
|---|---|
| **Being active:** standing in a war zone that your side doesn't control | 1 point every 15 seconds |
| **Killing an enemy fighter** | Depends on both players' military ranks. See [Military Ranks](Military-Ranks-and-War-Lives.md#military-ranks) |
| **Capturing chunks** in a war zone | 10 to 500 points, depending on the chunk. See [Sieges](Sieges.md) |

Every death at the hands of an enemy costs you a **war life**. Once you're out of lives, you're out of the fight. See [War Lives](Military-Ranks-and-War-Lives.md#war-lives).

Use `/war info <war>` to see the current scores, the factions and the war zones at any time.

### 3. The end of the war

The war is checked regularly and ends as soon as one of these happens:

- **A faction reaches its score target.** The target depends on the war goal (for example 30,000 points in a conquest).
- **A faction controls every war zone.** War camps don't count.
- **A faction loses all of its war zones.** In most war goals, a faction that controls no war zones at all loses immediately.
- **Time runs out.** The faction with the most points wins. A tie is a draw.

If two factions meet a win condition at the same moment, the war ends in a draw.

When the war ends, the result is announced and the war goal is carried out: land changes hands, settlements join countries, regions break away and so on. In a draw, nothing changes. War camps are removed and damaged fortress areas are restored.

---

## War immunity

If you're a **defender** and you **lose** a war, your settlement or country gets **7 days of war immunity**. During that time, no one can declare a conquest or subjugation against you. The server announces when the immunity runs out.

Winners, attackers and draws don't get immunity. Revolts and claim disputes ignore immunity altogether.

---

## Restrictions while at war

### Your settlement and country are locked

While your settlement or country is part of a war (from declaration until the war ends), many normal actions are blocked so that nobody can dodge the consequences. For example:

- Citizens can't join or leave the settlement.
- Settlement and country ranks can't be changed.
- Money can't be withdrawn from the settlement or country bank.
- Settlements can't join, leave or merge with countries, and can't be deleted.
- Land can't be claimed or unclaimed, and nobody can claim chunks inside an active war zone or found a new settlement in one.
- Settlements and countries at war can't be removed for bankruptcy.

### Rules inside war zones

For war participants inside an active war zone:

- **PvP is always on** between fighters in the war.
- **Elytras and riptide tridents don't work.**
- **Cooldowns:** ender pearls 15 seconds, wind charges 10 seconds, golden apples 15 seconds.
- **Cobwebs** can be placed and broken anywhere in the zone, even without build permissions.
- **Keep-inventory** from settlements doesn't apply in war zones.

### Graves

Whether you get a grave when you die during a war depends on where you die:

| Where you die | What happens to your items |
|---|---|
| In your own faction's war zone | You get a grave |
| In an enemy war zone | Your items drop on the ground |
| In the wilderness or a third party's land | Your items drop on the ground |

Outsiders who meddle in a war are punished. If a player who isn't part of the war kills a fighter, the fighter always gets a grave. If an outsider dies in a war zone, they never get one.

---

## Statistics

Your personal war record (score, kills, deaths and captures) is tracked across all the wars you fight in.
