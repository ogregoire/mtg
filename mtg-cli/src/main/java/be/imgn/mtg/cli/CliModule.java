package be.imgn.mtg.cli;

import be.imgn.inject.Eager;
import be.imgn.inject.Provides;
import be.imgn.inject.Singleton;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;

/** What the commands need from outside the program. */
final class CliModule {
    private CliModule() {}

    @Provides
    static Console console() {
        return new Console(stream(FileDescriptor.out), stream(FileDescriptor.err));
    }

    private static PrintStream stream(FileDescriptor descriptor) {
        return new PrintStream(new FileOutputStream(descriptor), true, StandardCharsets.UTF_8);
    }

    @Provides
    static Clock clock() {
        return Clock.system(ZoneId.systemDefault());
    }

    @Provides
    @Singleton
    static Workspace workspace() {
        return Workspace.of(Path.of(System.getProperty("mtg.root", "")));
    }

    @Provides
    @Eager
    @Singleton
    static Configuration configuration(Workspace workspace) {
        return Configuration.read(workspace.root().resolve("mtg.toml"));
    }
}
