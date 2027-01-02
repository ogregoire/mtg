package be.imgn.mtg.cli;

import be.imgn.inject.Eager;
import be.imgn.inject.Provides;
import be.imgn.inject.Singleton;
import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.collection.CollectionStore;
import be.imgn.mtg.collection.PlayerCollections;
import be.imgn.mtg.db.CardSync;
import be.imgn.mtg.db.DatabasePrints;
import be.imgn.mtg.db.ScryfallWeb;
import be.imgn.mtg.fixtures.FixtureWriter;
import be.imgn.mtg.gui.Gui;
import be.imgn.mtg.parser.CardParser;
import be.imgn.mtg.products.BoosterCatalog;
import be.imgn.mtg.products.BoosterOpener;
import be.imgn.mtg.rules.RulesDownloader;
import be.imgn.mtg.rules.RulesLibrary;
import be.imgn.mtg.rules.Web;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.random.RandomGenerator;

/** What the commands need from outside the program. */
final class CliModule {
    /** How this application names itself to the sites it downloads from. */
    static final String USER_AGENT = "mtg/1.0";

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

    @Provides
    @Singleton
    static HttpClient httpClient() {
        return HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofMinutes(1))
                .build();
    }

    @Provides
    static RulesLibrary rulesLibrary(Workspace workspace) {
        return new RulesLibrary(workspace.root().resolve("docs/rules"));
    }

    @Provides
    static RulesDownloader rulesDownloader(RulesLibrary library, Web web, Clock clock, Workspace workspace) {
        return new RulesDownloader(library, web, clock, workspace.downloads().resolve("rules-last-check.txt"));
    }

    @Provides
    static CardSync cardSync(ScryfallWeb web, Clock clock, Configuration configuration, Workspace workspace) {
        return new CardSync(
                web,
                clock,
                configuration.refreshAfter(),
                new CardSync.Directories(workspace.downloads(), workspace.database(), workspace.temporary()));
    }

    @Provides
    static PrintSource printSource(Workspace workspace) {
        return new DatabasePrints(workspace.database(), workspace.temporary());
    }

    @Provides
    static BoosterCatalog boosterCatalog(PrintSource prints) {
        return new BoosterCatalog(prints);
    }

    @Provides
    static BoosterOpener boosterOpener() {
        return new BoosterOpener();
    }

    /** The chance of the boosters: a new generator, with a seed that nobody knows. */
    @Provides
    static RandomGenerator randomGenerator() {
        return new SecureRandom();
    }

    @Provides
    static CollectionStore collectionStore(Workspace workspace) {
        return new CollectionStore(workspace.collection(), workspace.temporary());
    }

    @Provides
    static PlayerCollections playerCollections(
            CollectionStore store, BoosterCatalog catalog, BoosterOpener opener, RandomGenerator random) {
        return new PlayerCollections(store, catalog, opener, random);
    }

    @Provides
    static Gui gui(PlayerCollections collections, BoosterCatalog catalog, PrintSource prints) {
        return new Gui(collections, catalog, prints);
    }

    @Provides
    static CardParser cardParser() {
        return new CardParser();
    }

    @Provides
    static FixtureWriter fixtureWriter(Workspace workspace) {
        return new FixtureWriter(workspace.root().resolve("mtg-fixtures"));
    }
}
