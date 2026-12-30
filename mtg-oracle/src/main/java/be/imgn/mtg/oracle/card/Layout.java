package be.imgn.mtg.oracle.card;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/** How the faces of a card are arranged. */
@Rule("200.1")
public sealed interface Layout {
    /**
     * A card with one face.
     *
     * @param face the face
     */
    @Rule("200.1")
    record Normal(Face face) implements Layout {
        public Normal {
            requireNonNull(face, "face");
        }
    }

    /**
     * A split card, with two halves.
     *
     * @param left the left half
     * @param right the right half
     */
    @Rule("709.1")
    record Split(Face left, Face right) implements Layout {
        public Split {
            requireNonNull(left, "left");
            requireNonNull(right, "right");
        }
    }

    /**
     * A flip card.
     *
     * @param normal the top half
     * @param flipped the bottom half
     */
    @Rule("710.1")
    record Flip(Face normal, Face flipped) implements Layout {
        public Flip {
            requireNonNull(normal, "normal");
            requireNonNull(flipped, "flipped");
        }
    }

    /**
     * A nonmodal double-faced card.
     *
     * @param front the front face
     * @param back the back face
     */
    @Rule("712.1")
    record Transforming(Face front, Face back) implements Layout {
        public Transforming {
            requireNonNull(front, "front");
            requireNonNull(back, "back");
        }
    }

    /**
     * A modal double-faced card.
     *
     * @param front the front face
     * @param back the back face
     */
    @Rule("712.1")
    record Modal(Face front, Face back) implements Layout {
        public Modal {
            requireNonNull(front, "front");
            requireNonNull(back, "back");
        }
    }

    /**
     * A card with a second, smaller frame that offers an alternative way to cast it.
     *
     * @param normal the normal characteristics
     * @param alternative the alternative characteristics
     */
    @Rule({"716.2", "721.2"})
    record Inset(Face normal, Face alternative) implements Layout {
        public Inset {
            requireNonNull(normal, "normal");
            requireNonNull(alternative, "alternative");
        }
    }
}
