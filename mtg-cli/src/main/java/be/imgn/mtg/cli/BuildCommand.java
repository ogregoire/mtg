package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import java.util.List;

/**
 * Shows {@code build} in the usage. The launcher runs the builds itself, so that they work when the project does not
 * compile.
 */
@IntoMap(value = Command.class, key = "build")
public final class BuildCommand implements Command {
    /** Creates the command. */
    @Inject
    public BuildCommand() {}

    @Override
    public String summary() {
        return "Builds the project and runs all tests; with a module, only that module and those it depends on";
    }

    @Override
    public int run(List<String> arguments) {
        throw CommandException.usage("Run ./mtg build, which does not reach this program.");
    }
}
