#!/bin/sh
# PreToolUse hook of rules-expert: its shell can only look up rules.
. "$(dirname "$0")/lib.sh"

why='rules-expert only runs ./mtg rules show <number> and ./mtg rules search "<text>", one per call. To read more, use the Read and Grep tools.'
command=$(value command)
case $command in
  './mtg rules show '* | './mtg rules search '*) ;;
  *) block "$why" ;;
esac
# Nothing that could run, write or expand something else. The quotes around the text are escaped in JSON.
rest=$(printf '%s' "$command" | sed 's/\\"//g')
case $rest in
  *[\;\&\|\<\>\$\`\(\)\\]*) block "$why" ;;
esac
exit 0
