package be.imgn.mtg.db.json;

import be.imgn.gaia.core.collect.Maps;
import be.imgn.json.bind.JsonName;
import be.imgn.json.bind.JsonRecord;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.Rarity;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The members of a card in the bulk data that the project uses.
 *
 * @param id the identifier of this printing: the card of one set with one collector number
 * @param oracleId the identifier of the card, which a reversible card only has on its faces
 * @param name the name
 * @param lang the language
 * @param layout how the faces are arranged
 * @param manaCost the mana cost, if it is not on the faces
 * @param typeLine the type line, if it is not on the faces
 * @param oracleText the oracle text, if it is not on the faces
 * @param power the power, if any
 * @param toughness the toughness, if any
 * @param loyalty the loyalty, if any
 * @param defense the defense, if any
 * @param colorIndicator the colors of the color indicator, if any
 * @param cardFaces the faces, if there are several
 * @param set the code of the set
 * @param setName the name of the set
 * @param setType the kind of set
 * @param releasedAt when this printing was or will be released
 * @param collectorNumber the collector number in the set
 * @param rarity the rarity in the set
 * @param finishes the finishes that this printing exists in
 * @param booster whether this printing is found in boosters
 * @param borderColor the colour of the border
 * @param legalities whether the card is legal, restricted, banned or not legal, by format
 */
@JsonRecord
public record ScryfallCard(
        UUID id,
        @JsonName("oracle_id") @Nullable UUID oracleId,
        String name,
        String lang,
        String layout,
        @JsonName("mana_cost") @Nullable String manaCost,
        @JsonName("type_line") @Nullable String typeLine,
        @JsonName("oracle_text") @Nullable String oracleText,
        @Nullable String power,
        @Nullable String toughness,
        @Nullable String loyalty,
        @Nullable String defense,
        @JsonName("color_indicator") @Nullable List<String> colorIndicator,
        @JsonName("card_faces") @Nullable List<Face> cardFaces,
        String set,
        @JsonName("set_name") String setName,
        @JsonName("set_type") String setType,
        @JsonName("released_at") LocalDate releasedAt,
        @JsonName("collector_number") String collectorNumber,
        String rarity,
        List<String> finishes,
        boolean booster,
        @JsonName("border_color") String borderColor,
        Map<String, String> legalities) {
    private static final String ENGLISH = "en";

    /** The same card printed on both sides, sometimes with the two faces of a double-faced card. */
    private static final String REVERSIBLE = "reversible_card";

    /** What Scryfall lists among the cards, but cannot be part of a deck or a game as a card. */
    private static final Set<String> NOT_CARDS =
            Set.of("art_series", "double_faced_token", "emblem", "front_card", "token");

    public ScryfallCard {
        colorIndicator = colorIndicator == null ? null : List.copyOf(colorIndicator);
        cardFaces = cardFaces == null ? null : List.copyOf(cardFaces);
        finishes = List.copyOf(finishes);
        legalities = Maps.mapCopy(legalities);
    }

    /**
     * Returns whether this is a card, in English.
     *
     * @return whether to import it
     */
    public boolean isImported() {
        return lang.equals(ENGLISH)
                && !NOT_CARDS.contains(layout)
                && !printedCards().isEmpty();
    }

    /**
     * Returns the cards that this printing contains: one, unless it is reversible. A reversible token contains none.
     *
     * @return the identifiers of the cards
     */
    public List<UUID> printedCards() {
        if (oracleId != null) {
            return List.of(oracleId);
        }
        if (cardFaces == null || cardFaces.stream().anyMatch(face -> face.oracleId() == null)) {
            throw new IllegalArgumentException(name + " has no oracle_id");
        }
        var cards = cardFaces.stream()
                .filter(face -> face.layout() == null || !NOT_CARDS.contains(face.layout()))
                .map(Face::oracleId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return cards;
    }

    /**
     * Returns whether other printings must provide the data, because this one repeats faces.
     *
     * @return whether it is reversible
     */
    public boolean isReversible() {
        return layout.equals(REVERSIBLE);
    }

    /**
     * Returns the part that affects the game.
     *
     * @return the data of the card
     */
    public CardData toCardData() {
        var faces = new ArrayList<FaceData>();
        if (cardFaces == null) {
            faces.add(new Face(
                            oracleId,
                            name,
                            layout,
                            manaCost,
                            typeLine,
                            oracleText,
                            power,
                            toughness,
                            loyalty,
                            defense,
                            colorIndicator)
                    .toFaceData());
        } else {
            cardFaces.forEach(face -> faces.add(face.toFaceData()));
        }
        return new CardData(printedCards().getFirst(), name, layout, faces);
    }

    /**
     * Returns the prints of this printing: one for each finish.
     *
     * @return the prints
     * @throws IllegalArgumentException if a rarity or a finish is unknown
     */
    public List<PrintData> toPrints() {
        var type = typeLine != null ? typeLine : firstFaceTypeLine();
        var card = printedCards().getFirst();
        return finishes.stream()
                .map(finish -> new PrintData(
                        id,
                        Finish.of(finish),
                        set,
                        collectorNumber,
                        card,
                        name,
                        type,
                        Rarity.of(rarity),
                        booster,
                        borderColor))
                .toList();
    }

    private String firstFaceTypeLine() {
        if (cardFaces == null || cardFaces.isEmpty()) {
            return "";
        }
        var type = cardFaces.getFirst().typeLine();
        return type == null ? "" : type;
    }

    /**
     * One face or part of a card.
     *
     * @param oracleId the identifier of the card, only on a reversible card
     * @param name the name
     * @param layout the layout, only on a reversible card
     * @param manaCost the mana cost, if any
     * @param typeLine the type line, if any
     * @param oracleText the oracle text, if any
     * @param power the power, if any
     * @param toughness the toughness, if any
     * @param loyalty the loyalty, if any
     * @param defense the defense, if any
     * @param colorIndicator the colors of the color indicator, if any
     */
    public record Face(
            @JsonName("oracle_id") @Nullable UUID oracleId,
            String name,
            @Nullable String layout,
            @JsonName("mana_cost") @Nullable String manaCost,
            @JsonName("type_line") @Nullable String typeLine,
            @JsonName("oracle_text") @Nullable String oracleText,
            @Nullable String power,
            @Nullable String toughness,
            @Nullable String loyalty,
            @Nullable String defense,
            @JsonName("color_indicator") @Nullable List<String> colorIndicator) {
        public Face {
            colorIndicator = colorIndicator == null ? null : List.copyOf(colorIndicator);
        }

        private FaceData toFaceData() {
            return new FaceData(
                    name,
                    manaCost == null ? "" : manaCost,
                    typeLine == null ? "" : typeLine,
                    oracleText == null ? "" : oracleText,
                    power,
                    toughness,
                    loyalty,
                    defense,
                    colorIndicator == null ? List.of() : colorIndicator);
        }
    }
}
