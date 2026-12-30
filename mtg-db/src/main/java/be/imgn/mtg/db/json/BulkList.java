package be.imgn.mtg.db.json;

import be.imgn.json.bind.JsonName;
import be.imgn.json.bind.JsonRecord;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.List;

/**
 * The list of bulk files that Scryfall offers.
 *
 * @param data the files
 */
@JsonRecord
public record BulkList(List<BulkFile> data) {
    public BulkList {
        data = List.copyOf(data);
    }

    /**
     * Returns the file of a type.
     *
     * @param type the type
     * @return the file
     * @throws IOException if there is no such file
     */
    public BulkFile file(String type) throws IOException {
        return data.stream()
                .filter(file -> file.type().equals(type))
                .findFirst()
                .orElseThrow(() -> new IOException("Scryfall offers no bulk file of the type " + type));
    }

    /**
     * A bulk file.
     *
     * @param type what it contains
     * @param updatedAt when Scryfall last changed it
     * @param address where to download it as compressed JSON Lines
     */
    public record BulkFile(
            String type,
            @JsonName("updated_at") Instant updatedAt,
            @JsonName("jsonl_download_uri") URI address) {
        /**
         * Returns the name of the file, which contains the time of its last change.
         *
         * @return the name
         */
        public String fileName() {
            var path = address.getPath();
            return path.substring(path.lastIndexOf('/') + 1);
        }
    }
}
