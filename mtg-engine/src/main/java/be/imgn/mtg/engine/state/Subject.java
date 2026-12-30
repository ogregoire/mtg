package be.imgn.mtg.engine.state;

import be.imgn.mtg.annotations.Rule;

/** Something that can be a target, be dealt damage, or have something attached to it: an object or a player. */
@Rule("115.1")
public sealed interface Subject permits ObjectId, PlayerId {}
