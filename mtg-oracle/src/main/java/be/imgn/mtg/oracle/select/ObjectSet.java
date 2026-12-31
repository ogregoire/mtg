package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;

/**
 * Objects as a group, to count them or to choose among them: those of a kind in a zone, or those that words point at.
 */
@Rule("608.2h")
public sealed interface ObjectSet permits Objects, Selection.OfObjects {}
