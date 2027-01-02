package be.imgn.mtg.products;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.Rarity;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/** Makes prints for tests. */
final class TestPrints {
    private TestPrints() {}

    /** Returns a print of a card that is named after its number. */
    static PrintData print(int card, Finish finish) {
        var oracleId = UUID.nameUUIDFromBytes(("card " + card).getBytes(StandardCharsets.UTF_8));
        var scryfallId = UUID.nameUUIDFromBytes(("print " + card + finish).getBytes(StandardCharsets.UTF_8));
        return new PrintData(
                scryfallId,
                finish,
                "tst",
                String.valueOf(card),
                oracleId,
                "Card " + card,
                "Creature",
                Rarity.COMMON,
                true,
                "black");
    }

    /** Returns the normal prints of the cards with the numbers from a first to a last one. */
    static List<PrintData> prints(int first, int last) {
        return IntStream.rangeClosed(first, last)
                .mapToObj(card -> print(card, Finish.NONFOIL))
                .toList();
    }
}
