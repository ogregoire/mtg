package be.imgn.mtg.carddata;

import java.util.List;
import java.util.Optional;

/** Where the prints come from: the card database, or the fixtures in tests. */
public interface PrintSource {
    /**
     * Lists the prints of a set, in every finish, including those that are not in its boosters.
     *
     * @param set the code of the set, whatever the case
     * @return the prints, in {@link PrintData#ORDER}; none if the set is unknown
     */
    List<PrintData> prints(String set);

    /**
     * Finds a print.
     *
     * @param id its identifier
     * @return the print, if it exists
     */
    Optional<PrintData> print(PrintId id);
}
