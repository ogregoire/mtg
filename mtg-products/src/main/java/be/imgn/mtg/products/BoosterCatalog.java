package be.imgn.mtg.products;

import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.products.definition.BoosterDefinition;
import be.imgn.toml.Toml;
import be.imgn.toml.TomlMappingException;
import be.imgn.toml.TomlParseException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The boosters that exist. Each is defined by a file of this module, named after its code, and is built from the prints
 * of its set: a new booster needs a file and a line here, and no code.
 */
public final class BoosterCatalog {
    /** The codes of the products, each with a file {@code <code>.toml} beside this class. */
    private static final List<String> CODES = List.of("8ed");

    private final PrintSource prints;

    /**
     * Creates the catalog.
     *
     * @param prints where the prints of the sets come from
     */
    public BoosterCatalog(PrintSource prints) {
        this.prints = prints;
    }

    /**
     * Lists the products.
     *
     * @return their codes, in lower case
     */
    public List<String> codes() {
        return CODES;
    }

    /**
     * Finds a product.
     *
     * @param code its code, whatever the case
     * @return the product, if there is one with this code
     * @throws IllegalStateException if its definition is wrong, or does not match the prints of its set
     * @throws UncheckedIOException if its definition cannot be read
     */
    public Optional<BoosterProduct> find(String code) {
        var lower = code.toLowerCase(Locale.ROOT);
        if (!CODES.contains(lower)) {
            return Optional.empty();
        }
        var file = lower + ".toml";
        try (var resource = BoosterCatalog.class.getResourceAsStream(file)) {
            if (resource == null) {
                throw new IllegalStateException("The definition " + file + " is missing");
            }
            var text = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
            var definition = Toml.parse(text, BoosterDefinition.class);
            return Optional.of(definition.toProduct(prints.prints(definition.set())));
        } catch (TomlParseException | TomlMappingException | IllegalArgumentException e) {
            throw new IllegalStateException(file + ": " + e.getMessage(), e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Returns a product.
     *
     * @param code its code, whatever the case
     * @return the product
     * @throws IllegalArgumentException if there is no product with this code
     */
    public BoosterProduct product(String code) {
        return find(code)
                .orElseThrow(() -> new IllegalArgumentException(
                        "There is no booster \"%s\". The boosters are: %s".formatted(code, String.join(", ", CODES))));
    }
}
