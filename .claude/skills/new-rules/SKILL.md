---
name: new-rules
description: Apply a new version of the Magic Comprehensive Rules to the project. Use when ./mtg rules sync downloaded a version, when ./mtg rules check reports rules to review, or when docs/rules contains a version newer than the one in docs/rules/checked.toml.
---

# New rules

1. Run `./mtg rules sync`, unless the new version is already in `docs/rules`.
2. Run `./mtg rules check`. It lists every cited rule that disappeared or whose text changed, with both texts and the
   places that cite it.
3. For each rule that disappeared, find where its text went, with `./mtg rules search "<words of the old text>"`, and
   change every citation to the new number. If its text is gone, review the code that implements it: what it does may not
   be in the rules any more.
4. For each rule that changed, compare both texts.
   - Only the wording changed, or an example: the citation stays.
   - The number now belongs to another rule: change the citations, as in step 3. This is common, because a new subrule
     shifts the letters of those after it.
   - The meaning changed: open every place that cites the rule, and make the code do what the rule now says. Change the
     tests first. Ask `rules-expert` when the meaning is not clear.
5. A rule can also gain a subrule that nothing cites. Compare the neighbours of the cited rules in both versions:
   `git diff --no-index --word-diff=color docs/rules/<old>/rules.txt docs/rules/<new>/rules.txt`.
6. Update what the project takes from lists in the rules, such as the ability words of rule 207.2c, the subtypes of
   rule 205.3 and the keywords of rules 701 and 702.
7. Set `version` in `docs/rules/checked.toml` to the new version. Only do this when every rule listed by step 2 has been
   reviewed: it is what makes `./mtg rules check` compare with the new version from now on.
8. Run `./mtg rules check` and `./mtg build`. Both must pass.
9. Commit the new version together with the changes: `docs(rules): apply the rules of <date>`.
