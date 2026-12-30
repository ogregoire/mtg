package be.imgn.mtg.parser;

import be.imgn.mtg.carddata.FaceData;

/** A part of a card that is not understood. */
final class CardParseException extends Exception {
    private static final long serialVersionUID = 1L;

    private final String text;

    CardParseException(String text, String reason) {
        super(reason);
        this.text = text;
    }

    ParseResult.Failed in(FaceData face) {
        return new ParseResult.Failed(face.name(), text, String.valueOf(getMessage()));
    }
}
