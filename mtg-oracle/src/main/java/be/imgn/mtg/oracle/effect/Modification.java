package be.imgn.mtg.oracle.effect;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.WordKind;
import java.util.List;
import java.util.Set;

/** A change to the characteristics or the controller of an object. */
@Rule("613.1")
public sealed interface Modification {
    /**
     * It becomes a copy of an object.
     *
     * @param original what it copies
     */
    @Rule({"613.2a", "707.2"})
    record BecomeCopy(Selection.OfObjects original) implements Modification {
        public BecomeCopy {
            requireNonNull(original, "original");
        }
    }

    /**
     * A player gains control of it.
     *
     * @param player the new controller
     */
    @Rule("613.1b")
    record ChangeController(Selection.OfPlayers player) implements Modification {
        public ChangeController {
            requireNonNull(player, "player");
        }
    }

    /**
     * It gains types, in addition to its other types.
     *
     * @param types the added types
     */
    @Rule({"613.1d", "205.1b"})
    record AddTypes(TypeLine types) implements Modification {
        public AddTypes {
            requireNonNull(types, "types");
        }
    }

    /**
     * It has these types, and loses its other card types and subtypes.
     *
     * @param types the new types
     */
    @Rule({"613.1d", "205.1a"})
    record SetTypes(TypeLine types) implements Modification {
        public SetTypes {
            requireNonNull(types, "types");
        }
    }

    /**
     * It has these basic land types instead of its land types.
     *
     * @param types the new land types
     */
    @Rule({"613.1d", "305.7"})
    record SetBasicLandTypes(Set<LandType> types) implements Modification {
        public SetBasicLandTypes {
            types = setCopy(types);
        }
    }

    /**
     * It gains colors, in addition to its other colors.
     *
     * @param colors the added colors
     */
    @Rule({"613.1e", "105.3"})
    record AddColors(Set<Color> colors) implements Modification {
        public AddColors {
            colors = setCopy(colors);
        }
    }

    /**
     * It has these colors, or none, instead of its other colors.
     *
     * @param colors the new colors
     */
    @Rule({"613.1e", "105.3"})
    record SetColors(Set<ColorChoice> colors) implements Modification {
        public SetColors {
            colors = setCopy(colors);
        }
    }

    /**
     * It gains an ability.
     *
     * @param ability the ability
     */
    @Rule({"613.1f", "113.10a"})
    record GainAbility(WrittenAbility ability) implements Modification {
        public GainAbility {
            requireNonNull(ability, "ability");
        }
    }

    /**
     * It gains all activated abilities of other objects, as in "gains all activated abilities of target creature". An
     * ability that names the object that it is on is then about the object that gained it.
     *
     * @param of the objects whose activated abilities it gains
     */
    @Rule({"113.3b", "201.5", "613.1f"})
    record GainActivatedAbilities(Selection.OfObjects of) implements Modification {
        public GainActivatedAbilities {
            requireNonNull(of, "of");
        }
    }

    /**
     * It loses a keyword ability.
     *
     * @param keyword the keyword
     */
    @Rule({"613.1f", "113.10b"})
    record LoseKeyword(KeywordAbility.Simple keyword) implements Modification {
        public LoseKeyword {
            requireNonNull(keyword, "keyword");
        }
    }

    /**
     * It is still of subtypes, as in "It's still a Shapeshifter": it keeps them, and all its other types, whatever the
     * other changes of the same effect give it.
     *
     * @param subtypes the subtypes that the card names
     */
    @Rule({"205.1b", "205.3d"})
    record AddSubtypes(Set<Subtype> subtypes) implements Modification {
        public AddSubtypes {
            subtypes = setCopy(subtypes);
        }
    }

    /**
     * It has characteristics of another object in place of its own, as in "has the power, toughness, and creature types
     * of the last creature card exiled with it". While there is no such object, nothing changes.
     *
     * @param characteristics the characteristics, in the order of the card
     * @param of the object whose characteristics they are
     */
    @Rule({"613.1d", "613.4b"})
    record HaveCharacteristics(List<Characteristic> characteristics, Selection.OfObjects of) implements Modification {
        public HaveCharacteristics {
            characteristics = List.copyOf(characteristics);
            requireNonNull(of, "of");
        }
    }

    /** It loses all its abilities. */
    @Rule({"613.1f", "113.10b"})
    record LoseAllAbilities() implements Modification {}

    /**
     * It has this base power, toughness, or both.
     *
     * @param size the power, the toughness, or both
     */
    @Rule({"613.4a", "613.4b"})
    record SetPowerAndToughness(Size size) implements Modification {
        public SetPowerAndToughness {
            requireNonNull(size, "size");
        }
    }

    /**
     * It gets more or less power and toughness.
     *
     * @param size what is added to both
     */
    @Rule("613.4c")
    record AddPowerAndToughness(Size.Both size) implements Modification {
        public AddPowerAndToughness {
            requireNonNull(size, "size");
        }
    }

    /**
     * It gets more or less power and toughness several times, as in "gets +1/+1 for each Forest you control".
     *
     * @param count how many times
     * @param change what it gets each time
     */
    @Rule("613.4c")
    record ForEach(Amount count, AddPowerAndToughness change) implements Modification {
        public ForEach {
            requireNonNull(count, "count");
            requireNonNull(change, "change");
        }
    }

    /** Its power and toughness are switched. */
    @Rule("613.4d")
    record SwitchPowerToughness() implements Modification {}

    /**
     * Every instance of one word in the text becomes another word of the same kind, as in "replacing all instances of
     * one color word with another or one basic land type with another". The controller of the effect chooses both words
     * as the effect starts.
     *
     * @param kinds the kinds of word to choose from
     */
    @Rule({"608.2d", "612.1", "612.2", "613.1c"})
    record ReplaceWord(Set<WordKind> kinds) implements Modification {
        public ReplaceWord {
            kinds = Set.copyOf(kinds);
        }
    }
}
