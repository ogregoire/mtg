#!/bin/sh
# PreToolUse hook of card-implementer: it never changes the card tests nor their framework.
. "$(dirname "$0")/lib.sh"

why='card-implementer never changes mtg-engine-tests or mtg-engine-testing. If a test is wrong, stop and report why, with the rule: rules-expert decides, and card-test-writer corrects it.'
protected='mtg-engine-test(s|ing)'

matches() {
  printf '%s' "$1" | grep -qE "$2"
}

case $(value tool_name) in
  Edit | Write | MultiEdit | NotebookEdit)
    path=$(value file_path)$(value notebook_path)
    [ -n "$path" ] || block 'this hook cannot find the path in its input.'
    if matches "$path" "$protected"'([/\\]|$)'; then block "$why"; fi
    ;;
  Bash | PowerShell)
    command=$(value command)
    [ -n "$command" ] || block 'this hook cannot find the command in its input.'
    if matches "$command" "$protected"; then
      # Writing: a redirection into the path, a command that changes files, or git restoring them.
      if matches "$command" '>[^;&|]*'"$protected" ||
        matches "$command" '(^|[^[:alnum:]_-])(rm|mv|cp|tee|touch|truncate|patch|dd|install|ln|rmdir|mkdir|Set-Content|Add-Content|Out-File|New-Item|Remove-Item|Move-Item|Copy-Item)[[:space:]]' ||
        matches "$command" '(^|[^[:alnum:]_-])(sed|perl|ruby)[[:space:]]([^;&|]*[[:space:]])?-[[:alnum:]]*i' ||
        matches "$command" '(^|[^[:alnum:]_-])(python3?|node|java|ed|ex|vim?|awk)[[:space:]]' ||
        matches "$command" '(^|[^[:alnum:]_-])git[[:space:]]([^;&|]*[[:space:]])?(checkout|restore|apply|rm|mv|stash|reset|clean|am)([[:space:]]|$)'; then
        block "$why"
      fi
    fi
    ;;
esac
exit 0
