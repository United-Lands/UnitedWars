# Military Ranks and War Lives

Not everyone in a settlement or country at war is a soldier. **Military ranks** decide who fights and how much their kills are worth. **War lives** decide how long a fighter can stay in the fight.

Back to the [Wars Overview](Wars-Overview.md).

---

## Military ranks

### Why you need one

**A military rank is what makes you a fighter.** Without one, you're a civilian, even if your settlement or country is at war. Civilians:

- don't earn points for their faction
- don't count when capturing or defending chunks in a [siege](Sieges.md)
- are not covered by the war-zone PvP rules
- can't be hired as mercenaries

If you want to fight, ask your leaders for a rank **before the war goes active**. Once you're fighting in an active war, your rank can't be changed until the war is over.

### The ranks

| Rank | Kill value | Score multiplier | Notes |
|---|---|---|---|
| Civilian | n/a | n/a | Default for anyone without a rank. Can't fight. |
| Militia | 10 | ×0.9 | |
| Soldier | 100 | ×1.0 | |
| Officer | 200 | ×1.1 | |
| General | 500 | ×1.2 | **Unique:** only one per country (or independent settlement) |

The ranks have no command structure: an officer doesn't give orders to soldiers. The rank only changes how many points kills are worth:

- **Kill value** is what your faction's enemies earn for killing *you*.
- **Score multiplier** changes what *you* earn for your kills.

**Points for a kill = victim's kill value × killer's score multiplier**

Killing a **settlement mayor or country leader** is worth an extra **×1.5**.

**Examples:**

- A soldier kills an enemy officer: 200 × 1.0 = **200 points**.
- An officer kills an enemy militia member: 10 × 1.1 = **11 points**.
- A general kills an enemy general who is also their country's leader: 500 × 1.2 × 1.5 = **900 points**.

Higher ranks earn more for their kills, but they're also more valuable targets. An army made up only of officers scores well, but every officer it loses gives the enemy a lot of points.

### Who gives out ranks

Military ranks are managed by the **country**. Independent settlements (those not in a country) manage their own. Players whose country or settlement rank includes permission to manage military ranks can assign them:

- `/war militaryrank add <player> <rank>`
- `/war militaryrank remove <player>`

Each citizen can hold only one military rank at a time.

### When you lose your rank

Your military rank is tied to your settlement and country. **You lose it if you move to another settlement, or if your settlement joins or leaves a country.** Your new leaders will need to give you a new one.

**Revolts are a special case.** When a settlement revolts against its country, it manages its own military ranks for the length of the revolt. When the revolt ends, **all rebels lose their military ranks**, whatever the outcome. See [War Goals: Revolt](War-Goals.md#revolt).

---

## War lives

### How they work

Every fighter starts each war with **5 war lives**. Lives are counted separately for each war you take part in.

You lose one war life every time an **enemy fighter from the same war kills you**. Dying to anything else (falling, mobs, players from outside the war) doesn't cost you a life.

You'll get a message each time you lose a life, telling you how many are left.

### Running out

When you lose your **last** war life, you're eliminated from that war:

- You can't attack enemy fighters, and they can't attack you.
- You don't earn points for kills or for being active in war zones.
- You don't count when capturing or defending chunks.

You're still a member of your faction, and you can still help in other ways, such as building, supplying and scouting. But you can't change the outcome of the fighting any more.

### Things to keep in mind

- An eliminated fighter is worth nothing to the enemy. Kills only score points if **both** players still have lives left.
- Lives don't regenerate during a war. Five deaths over three days add up quickly, so pick your fights.
- Staff can adjust a player's war lives in special cases.
