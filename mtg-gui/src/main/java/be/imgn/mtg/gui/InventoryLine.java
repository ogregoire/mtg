package be.imgn.mtg.gui;

import be.imgn.mtg.carddata.PrintData;

/**
 * A line of the inventory: a print, and how many copies of it the player has.
 *
 * @param copies the number of copies
 * @param print the print
 */
public record InventoryLine(int copies, PrintData print) {}
