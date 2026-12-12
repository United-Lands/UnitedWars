# War Goals

Every war has a **war goal**. It decides who can declare the war, who the two sides are, which places become war zones and what the winner gets.

Back to the [Wars Overview](Wars-Overview.md).

> The numbers on this page are the server's current settings. Staff can change them, so treat them as a guide.

---

## At a glance

| | Conquest | Subjugation | Revolt | Claim dispute |
|---|---|---|---|---|
| **Declared by** | Country leader | Country leader | Settlement mayor | Starts automatically |
| **Target** | A region owned by another country | An independent settlement inside one of your regions | Your own country | An unclaimed region |
| **Cost** | 30 mobilisation | 30 mobilisation | 30 mobilisation | 10 mobilisation |
| **Score target** | 30,000 | 15,000 | 30,000 | 30,000 |
| **Allies allowed** | Countries, on both sides | No | Yes, with limits | Countries, on both sides |
| **Respects war immunity** | Yes | Yes | No | No |
| **Winner gets** | The region | The settlement joins the country | Independence, or the whole country | The region |

All wars last up to **3 days**, and every fighter has **5 war lives**.

### How a war is won

These rules apply to every war goal unless a section below says otherwise:

- **Reach the score target**, or
- **Control every war zone** (war camps don't count), or
- **Have the most points when time runs out.**

A faction that controls **no** war zones at all **loses immediately**.

How to take control of a war zone is explained on the [Sieges](Sieges.md) page.

---

## Conquest

*A country goes to war to take a region from another country.*

**Who:** A **country leader** declares the conquest on a region that belongs to another country. The target country can't have war immunity.

**Sides:** The attacking country against the country that owns the region. Both sides can invite other **countries** to join them during warmup.

**War zones:**

- **Target:** Every settlement in the region that belongs to a country becomes a war zone. If the region has no such settlements, a war zone is placed in the region itself instead.
- **Counterattack:** The attacker also has something to lose. The attacker's region that lies **closest** to the target becomes a war zone too, chosen by the same rules. The defenders can strike back there.

**If the attackers win:**

- The region and all of the defending country's settlements in it **join the attacking country**.
- If the defending country's capital was in that region, another of its settlements becomes the new capital.
- If that was the defending country's **last region**, the country is **dissolved**, and whatever is left in its bank goes to the winner.

**If the defenders win, or it's a draw:** Nothing changes hands. Losing defenders get [war immunity](Wars-Overview.md#war-immunity).

---

## Subjugation

*A country forces an independent settlement inside its territory to join it.*

**Who:** A **country leader** declares the subjugation on a settlement that:

- doesn't belong to any country, and
- lies in a region that belongs to the attacking country.

The settlement can't have war immunity.

**Sides:** The attacking country against the settlement. **No allies** can be invited; subjugations are fought alone.

**War zones:**

- **Target:** The settlement itself.
- **Counterattack:** The attacker's region that lies **closest** to the settlement (not counting the region the settlement is in) also becomes a war zone, so the settlement can strike back.

**If the attackers win:** The settlement **joins the attacking country**.

**If the settlement wins, or it's a draw:** The settlement stays independent. If it loses, it gets [war immunity](Wars-Overview.md#war-immunity).

---

## Revolt

*A settlement rises up against its own country.*

**Who:** The **mayor** of a settlement that belongs to a country can declare a revolt against that country, targeting their own region. A country's **capital** can't revolt.

**Sides:** The **Rebels**, led by the revolting settlement, against the **Loyalists**, led by the country.

**Allies:**

- **Rebels** can invite:
  - other settlements of the same country, as long as they're **not in the capital's region**
  - independent settlements in the rebels' own region
  - other countries
- **Loyalists** can invite other countries.

**War zones:**

- The revolting settlement, held by the rebels.
- A war zone in the rebels' region, held by the loyalists.
- Every settlement that joins the rebels adds its own settlement as a war zone, plus a war zone in its region if that region doesn't have one yet.

**Special rules:**

- **Rebels lose their country ranks** as soon as the revolt is declared, and they don't get them back, whatever the outcome.
- **Rebels manage their own military ranks** during the revolt, and **lose them all when the revolt ends**. See [Military Ranks](Military-Ranks-and-War-Lives.md#when-you-lose-your-rank).
- Loyalists don't lose just because they control no war zones. Only the rebels can lose that way.
- Revolts ignore war immunity.

**If the rebels win:**

- **Normally:** Every region the rebels fought from **breaks away from the country** and becomes independent, together with all of the country's settlements in it.
- **If the revolt started in the capital's region:** The rebels **take over the whole country** instead. Their settlement becomes the new capital, their mayor becomes the new leader, and everyone in the country loses their country ranks.

**If the loyalists win, or it's a draw:** The uprising fails, and the rebels stay part of the country.

---

## Claim dispute

*Two countries fight over an unclaimed region.*

**Who:** Claim disputes **can't be declared with a war book**. One starts when a country tries to claim a region that **another country is already claiming**. You'll be asked to confirm, because approving the claim starts a war. The country that starts the dispute pays the mobilisation cost.

**Sides:** The two claiming countries. Both sides can invite other **countries** to join them.

**War zone:** A single **neutral** war zone in the disputed region. Nobody controls it at the start. Its capture point has 500 HP.

**Special rules:**

- The pending claim on the region is cancelled when the dispute starts. While the war is on, no one else can claim the region.
- Neither side loses just because it controls no war zones: with a single neutral zone, that's where everyone starts.
- Claim disputes ignore war immunity, and the loser doesn't get any.

**The winner:** The region joins the winning country, and that country's leader becomes its administrator.

**In a draw:** The region stays unclaimed.
