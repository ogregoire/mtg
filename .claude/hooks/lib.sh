# Shared by the hooks: reads the JSON of a tool call without needing any program but sh and sed.
# A quote inside a JSON string is always escaped, so "key": only matches a real key, never the text of an edit.

block() {
  printf 'Blocked: %s\n' "$1" >&2
  exit 2
}

input=$(cat | tr '\n' ' ')
case $input in
  *'"tool_name"'*'"tool_input"'* | *'"tool_input"'*'"tool_name"'*) ;;
  *) block 'this hook cannot read its input.' ;;
esac

# Prints the string value of a key, still escaped, or nothing.
value() {
  printf '%s' "$input" | sed -n -E 's/.*"'"$1"'"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p'
}
