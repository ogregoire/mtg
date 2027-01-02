package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.gui.Gui;
import java.util.List;

/** {@code ./mtg gui}. */
@IntoMap(value = Command.class, key = "gui")
public final class GuiCommand implements Command {
    private static final String USAGE = "Usage: ./mtg gui " + Players.OPTION;

    private final Gui gui;

    /**
     * Creates the command.
     *
     * @param gui what shows the windows
     */
    @Inject
    public GuiCommand(Gui gui) {
        this.gui = gui;
    }

    @Override
    public String summary() {
        return "Opens the window of a player: get boosters, open them, and see the inventory";
    }

    @Override
    public int run(List<String> arguments) {
        var selection = Players.select(arguments, USAGE);
        if (!selection.arguments().isEmpty()) {
            throw CommandException.usage(USAGE);
        }
        try {
            gui.show(selection.player());
        } catch (IllegalStateException e) {
            throw CommandException.failure(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw CommandException.failure("The window was interrupted.");
        }
        return SUCCESS;
    }
}
