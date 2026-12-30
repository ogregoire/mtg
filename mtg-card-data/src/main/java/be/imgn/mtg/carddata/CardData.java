package be.imgn.mtg.carddata;

import be.imgn.json.bind.JsonRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The part of a card's data that affects the game.
 *
 * @param oracleId the identifier of the card, the same for all its printings
 * @param name the full name, with the names of all faces for a card that has several
 * @param layout how the faces are arranged, in the words of Scryfall
 * @param faces the faces or parts, of which most cards have only one
 */
@JsonRecord
public record CardData(UUID oracleId, String name, String layout, List<FaceData> faces) {
    public CardData {
        faces = List.copyOf(faces);
        if (faces.isEmpty()) {
            throw new IllegalArgumentException(name + " has no face");
        }
    }

    /**
     * Returns the length of all the oracle text of the card.
     *
     * @return the number of characters
     */
    public int textLength() {
        return faces.stream().mapToInt(face -> face.oracleText().length()).sum();
    }

    /**
     * Describes how this card differs from an older version of it.
     *
     * @param older the older version
     * @return one text for each difference, with the old and the new value
     */
    public List<String> changesSince(CardData older) {
        var changes = new ArrayList<String>();
        if (!older.layout.equals(layout)) {
            changes.add("layout: %s -> %s".formatted(older.layout, layout));
        }
        if (older.faces.size() != faces.size()) {
            changes.add("faces: %d -> %d".formatted(older.faces.size(), faces.size()));
            return changes;
        }
        for (var i = 0; i < faces.size(); i++) {
            changes.addAll(faces.get(i).changesSince(older.faces.get(i)));
        }
        return changes;
    }
}
