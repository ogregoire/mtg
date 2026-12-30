package be.imgn.mtg.db.json;

import be.imgn.json.bind.JsonName;
import be.imgn.json.bind.JsonRecord;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The members of a ruling in the bulk data that the project uses.
 *
 * @param oracleId the card
 * @param publishedAt when it was published
 * @param comment the text
 */
@JsonRecord
public record ScryfallRuling(
        @JsonName("oracle_id") UUID oracleId,
        @JsonName("published_at") LocalDate publishedAt,
        String comment) {}
