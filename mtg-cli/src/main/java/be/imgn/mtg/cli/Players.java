package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.collection.CollectionException;
import be.imgn.mtg.collection.PlayerId;
import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** What the commands about the collections of the players share. */
public final class Players {
    /** The option that names the player, for the usage of the commands. */
    static final String OPTION = "[--player <name>]";

    /** The player of a command that names none. */
    private static final PlayerId DEFAULT = new PlayerId("player");

    private final PrintSource prints;

    /**
     * Creates the helper.
     *
     * @param prints where the prints come from
     */
    @Inject
    public Players(PrintSource prints) {
        this.prints = prints;
    }

    /**
     * Takes the player out of the arguments of a command.
     *
     * @param arguments the arguments, with or without {@code --player <name>}
     * @param usage the usage of the command
     * @return the player, and the other arguments
     * @throws CommandException if the option has no name
     */
    static Selection select(List<String> arguments, String usage) {
        var others = new ArrayList<>(arguments);
        var option = others.indexOf("--player");
        if (option < 0) {
            return new Selection(DEFAULT, others);
        }
        if (option + 1 >= others.size() || others.get(option + 1).isBlank()) {
            throw CommandException.usage(usage);
        }
        var player = new PlayerId(others.get(option + 1));
        others.subList(option, option + 2).clear();
        return new Selection(player, others);
    }

    /**
     * Does something with the collections, and turns what goes wrong into the message of a command.
     *
     * @param work what to do
     * @param <T> the type of the result
     * @return the result
     * @throws CommandException if the collections or the card database cannot be used
     */
    <T> T run(Supplier<T> work) {
        try {
            return work.get();
        } catch (CollectionException e) {
            throw CommandException.failure(e);
        } catch (UncheckedIOException e) {
            var cause = e.getCause();
            if (cause instanceof NoSuchFileException) {
                throw CommandException.failure("There is no card database yet. Run ./mtg db sync first.");
            }
            throw CommandException.failure(cause == null ? e : cause);
        }
    }

    /**
     * Finds the print of an identifier.
     *
     * @param id the identifier
     * @return the print
     * @throws CommandException if the card database does not have it
     */
    PrintData print(PrintId id) {
        return run(() -> prints.print(id))
                .orElseThrow(() -> CommandException.failure("The card database has no print " + id));
    }

    /**
     * The player of a command.
     *
     * @param player the player
     * @param arguments the other arguments
     */
    record Selection(PlayerId player, List<String> arguments) {}
}
