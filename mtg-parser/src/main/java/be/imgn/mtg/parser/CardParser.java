package be.imgn.mtg.parser;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Face;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.TypeLine;
import com.google.common.labs.parse.Parser;
import com.google.mu.util.CharPredicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Turns the data of cards into the model. */
public final class CardParser {
    private static final Set<CardType> SPELLS = Set.of(CardType.INSTANT, CardType.SORCERY);

    private static final Parser<PrintedNumber> NUMBER = Parser.anyOf(
            sequence(
                    digits().map(Integer::parseInt),
                    string("+*").optional(),
                    (number, star) ->
                            star.isPresent() ? new PrintedNumber.StarPlus(number) : new PrintedNumber.Fixed(number)),
            string("*").thenReturn(new PrintedNumber.Star()),
            string("X").thenReturn(new PrintedNumber.X()));

    /** Creates a parser. */
    public CardParser() {}

    /**
     * Returns the oracle text of a face as the grammar sees it.
     *
     * @param face the face
     * @return the text, in which the card calls itself {@code ~}
     */
    @Rule("201.5")
    public static String text(FaceData face) {
        return SelfReferences.replace(face.name(), isLegendary(face), face.oracleText());
    }

    /**
     * Returns whether a face calls itself by a shorter form of its name.
     *
     * @param face the face
     * @return whether {@link #text} replaces such a form
     */
    @Rule("201.5c")
    public static boolean usesShortName(FaceData face) {
        return !text(face).equals(SelfReferences.replace(face.name(), false, face.oracleText()));
    }

    private static boolean isLegendary(FaceData face) {
        return Arrays.asList(face.typeLine().split(" ")).contains("Legendary");
    }

    /**
     * Parses a card.
     *
     * @param card the data of the card
     * @return its model, or what is not understood
     */
    public ParseResult parse(CardData card) {
        var ignored = new ArrayList<String>();
        var faces = new ArrayList<Face>();
        for (var face : card.faces()) {
            try {
                faces.add(face(face, ignored));
            } catch (CardParseException e) {
                return e.in(face);
            }
        }
        return layout(card.layout(), faces)
                .<ParseResult>map(layout -> new ParseResult.Parsed(new CardDefinition(layout), ignored))
                .orElseGet(() -> new ParseResult.Failed(card.name(), card.layout(), "This layout is not supported"));
    }

    @Rule("200.1")
    private static Optional<Layout> layout(String name, List<Face> faces) {
        if (faces.size() == 1) {
            return "normal".equals(name) ? Optional.of(new Layout.Normal(faces.getFirst())) : Optional.empty();
        }
        var first = faces.getFirst();
        var second = faces.getLast();
        return switch (name) {
            case "split" -> Optional.of(new Layout.Split(first, second));
            case "flip" -> Optional.of(new Layout.Flip(first, second));
            case "transform" -> Optional.of(new Layout.Transforming(first, second));
            case "modal_dfc" -> Optional.of(new Layout.Modal(first, second));
            case "adventure" -> Optional.of(new Layout.Inset(first, second));
            default -> Optional.empty();
        };
    }

    private static Face face(FaceData face, List<String> ignored) throws CardParseException {
        var types = read(Types.TYPE_LINE, face.typeLine());
        var cost = face.manaCost().isEmpty()
                ? new PrintedCost.None()
                : new PrintedCost.Mana(read(Symbols.MANA_COST, face.manaCost()));
        var indicator = new ArrayList<Color>();
        for (var letter : face.colorIndicator()) {
            indicator.add(read(Symbols.COLOR_LETTER, letter));
        }
        var abilities = new ArrayList<WrittenAbility>();
        var mentions = new Wording.Mentions();
        for (var paragraph : paragraphs(face, types, mentions)) {
            abilities.addAll(paragraph.abilities());
            ignored.addAll(paragraph.ignored());
        }
        if (!face.oracleText().isEmpty()) {
            try {
                Wording.check(mentions.inOrder(), types, abilities);
            } catch (UnclearTextException e) {
                throw new CardParseException(text(face), String.valueOf(e.getMessage()));
            }
        }
        return new Face(new Named(face.name()), cost, setCopy(indicator), types, stats(face), abilities);
    }

    /** Reads the text of a face once: the words that must agree with the rest of the card are reported meanwhile. */
    private static List<Paragraph> paragraphs(FaceData face, TypeLine types, Wording.Mentions mentions)
            throws CardParseException {
        if (face.oracleText().isEmpty()) {
            return List.of();
        }
        if (face.oracleText().indexOf(SelfReferences.SELF) >= 0) {
            throw new CardParseException(face.oracleText(), "The oracle text already contains ~");
        }
        var isSpell = types.cardTypes().stream().anyMatch(SPELLS::contains);
        var text = text(face);
        return Wording.<List<Paragraph>, CardParseException>reading(
                mentions, () -> read(isSpell ? Paragraphs.SPELL : Paragraphs.PERMANENT, text));
    }

    private static Stats stats(FaceData face) throws CardParseException {
        if (face.power() != null && face.toughness() != null) {
            return new Stats.Creature(read(NUMBER, face.power()), read(NUMBER, face.toughness()));
        }
        if (face.loyalty() != null) {
            return new Stats.Planeswalker(read(NUMBER, face.loyalty()));
        }
        if (face.defense() != null) {
            return new Stats.Battle(read(NUMBER, face.defense()));
        }
        return new Stats.None();
    }

    private static <T> T read(Parser<T> parser, String text) throws CardParseException {
        try {
            return parser.parseSkipping(CharPredicate.is(' '), text);
        } catch (Parser.ParseException e) {
            throw new CardParseException(text.substring(e.getSourceIndex()), String.valueOf(e.getMessage()));
        } catch (UnclearTextException e) {
            throw new CardParseException(text, String.valueOf(e.getMessage()));
        }
    }
}
