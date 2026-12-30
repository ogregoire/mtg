package be.imgn.mtg.cli;

import java.io.PrintStream;

/**
 * Where a command prints. Agents read stdout: it contains only the output of the command.
 *
 * @param out the output of the command
 * @param err the errors, and what is not part of the output
 */
public record Console(PrintStream out, PrintStream err) {}
